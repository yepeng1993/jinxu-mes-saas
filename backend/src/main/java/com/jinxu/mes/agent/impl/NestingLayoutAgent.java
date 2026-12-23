package com.jinxu.mes.agent.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.core.support.AgentPayloads;
import com.jinxu.mes.agent.spi.AgentCapabilities;
import com.jinxu.mes.agent.spi.AgentComponent;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 几何套料排版能力（nesting.layout）——本地兜底实现。
 *
 * <p>按零件「外接矩形」做 Bottom-Left 装箱（支持 90° 旋转、割缝/间距/板边留边、多张板），
 * 输出真实排版张数与利用率，供用料预算（material.budget）消费。</p>
 *
 * <p><b>云函数说明</b>：生产由 {@code deploy/fc-nesting-layout} 的 Python 引擎（Shapely 真实轮廓排样）
 * 承载，只需在 {@code jinxu.mes.agents} 中把 provider 切为 {@code cloud} 并填 URL；
 * 本实现用于云函数未启用时的确定性兜底，保证全链路可用。</p>
 */
@AgentComponent("几何套料排版")
public class NestingLayoutAgent extends AbstractLocalAgent<AgentRequest, AgentResponse> {

    private static final double DEFAULT_SHEET_LENGTH = 2440.0D;
    private static final double DEFAULT_SHEET_WIDTH = 1220.0D;
    private static final double DEFAULT_THICKNESS = 2.0D;
    private static final double DEFAULT_DENSITY = 7.85D;
    private static final double DEFAULT_KERF = 0.3D;
    private static final double DEFAULT_SPACING = 3.0D;
    private static final double DEFAULT_MARGIN = 10.0D;
    private static final int DEFAULT_MAX_SHEETS = 50;

    @Override
    protected String capabilityCode() {
        return AgentCapabilities.NESTING_LAYOUT;
    }

    @Override
    protected String versionCode() {
        return "1.0";
    }

    @Override
    protected java.util.Set<String> dependsOn() {
        return java.util.Set.of(AgentCapabilities.DRAWING_PARSE);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        JsonNode payload = input.getPayload();
        JsonNode options = payload.path("options");

        double kerf = AgentPayloads.num(options, "kerfMm") > 0 ? AgentPayloads.num(options, "kerfMm") : DEFAULT_KERF;
        double spacing = AgentPayloads.num(options, "spacingMm") > 0 ? AgentPayloads.num(options, "spacingMm") : DEFAULT_SPACING;
        double margin = AgentPayloads.num(options, "marginMm") > 0 ? AgentPayloads.num(options, "marginMm") : DEFAULT_MARGIN;
        boolean allowRotation = !options.has("allowRotation") || options.path("allowRotation").asBoolean(true);
        int maxSheets = AgentPayloads.intVal(options, "maxSheetsPerLayout");
        maxSheets = maxSheets > 0 ? maxSheets : DEFAULT_MAX_SHEETS;

        // 板材规格：优先 sheets[0]，否则顶层字段，最后默认板规
        JsonNode sheetsNode = payload.path("sheets");
        JsonNode sheetSpec = sheetsNode.isArray() && sheetsNode.size() > 0
                ? sheetsNode.get(0) : AgentPayloads.object();
        double sheetLength = AgentPayloads.num(sheetSpec, "lengthMm") > 0
                ? AgentPayloads.num(sheetSpec, "lengthMm") : AgentPayloads.num(payload, "sheetLengthMm");
        sheetLength = sheetLength > 0 ? sheetLength : DEFAULT_SHEET_LENGTH;
        double sheetWidth = AgentPayloads.num(sheetSpec, "widthMm") > 0
                ? AgentPayloads.num(sheetSpec, "widthMm") : AgentPayloads.num(payload, "sheetWidthMm");
        sheetWidth = sheetWidth > 0 ? sheetWidth : DEFAULT_SHEET_WIDTH;
        double thickness = AgentPayloads.num(sheetSpec, "thicknessMm") > 0
                ? AgentPayloads.num(sheetSpec, "thicknessMm") : AgentPayloads.num(payload, "thicknessMm");
        thickness = thickness > 0 ? thickness : DEFAULT_THICKNESS;
        double density = AgentPayloads.num(sheetSpec, "density") > 0
                ? AgentPayloads.num(sheetSpec, "density") : AgentPayloads.num(payload, "density");
        density = density > 0 ? density : DEFAULT_DENSITY;

        List<String> warnings = new ArrayList<>();
        if (sheetsNode.isArray() && sheetsNode.size() > 1) {
            warnings.add("当前版本仅支持单一板规，已取 sheets[0]");
        }

        // 展开零件实例：取外接矩形（outer 坐标或长宽），按面积降序 + id 稳定排序保证可复现
        List<PartInstance> instances = new ArrayList<>();
        for (JsonNode part : AgentPayloads.childArray(payload, "parts")) {
            double w = AgentPayloads.num(part, "lengthMm");
            double h = AgentPayloads.num(part, "widthMm");
            if ((w <= 0 || h <= 0) && part.path("outer").isArray()) {
                double[] bbox = bboxOf(part.path("outer"));
                w = bbox[0];
                h = bbox[1];
            }
            if (w <= 0 || h <= 0) {
                double area = AgentPayloads.num(part, "areaMm2");
                if (area <= 0) {
                    warnings.add("零件尺寸缺失，已跳过：" + AgentPayloads.text(part, "name"));
                    continue;
                }
                w = Math.sqrt(area);
                h = w;
            }
            int qty = Math.max(1, AgentPayloads.intVal(part, "qty"));
            String partId = AgentPayloads.text(part, "id");
            if (partId.isEmpty()) {
                partId = AgentPayloads.text(part, "name");
            }
            boolean rotate = part.has("allowRotate") ? part.path("allowRotate").asBoolean(true) : allowRotation;
            for (int seq = 1; seq <= qty; seq++) {
                instances.add(new PartInstance(partId, AgentPayloads.text(part, "name"), seq, w, h, rotate));
            }
        }
        instances.sort(Comparator.comparingDouble(PartInstance::area).reversed()
                .thenComparing(p -> p.id).thenComparing(p -> p.seq));

        List<LayoutSheet> sheets = new ArrayList<>();
        int unplaced = 0;
        for (PartInstance inst : instances) {
            boolean placed = false;
            for (LayoutSheet sheet : sheets) {
                if (sheet.tryPlace(inst, kerf, spacing)) {
                    placed = true;
                    break;
                }
            }
            if (placed) {
                continue;
            }
            if (sheets.size() >= maxSheets) {
                unplaced++;
                continue;
            }
            LayoutSheet sheet = new LayoutSheet(sheets.size(), sheetLength, sheetWidth, thickness, margin);
            sheets.add(sheet);
            if (sheet.tryPlace(inst, kerf, spacing)) {
                placed = true;
            }
            if (!placed) {
                unplaced++;
            }
        }
        if (unplaced > 0) {
            warnings.add("超出 " + maxSheets + " 张板限制，未排入零件实例数：" + unplaced);
        }

        double partArea = 0D;
        ArrayNode layouts = AgentPayloads.array();
        for (LayoutSheet sheet : sheets) {
            partArea += sheet.usedArea();
            layouts.add(sheet.toJson());
        }
        double sheetArea = sheetLength * sheetWidth;
        double utilization = sheetArea > 0 && !sheets.isEmpty()
                ? partArea / (sheetArea * sheets.size()) : 0D;
        double sheetWeight = sheetArea * thickness * density / 1_000_000.0D;

        ObjectNode result = AgentPayloads.object();
        result.put("sheetCount", sheets.size());
        result.put("nestingUtilization", round4(utilization));
        result.put("utilization", round4(utilization));
        result.put("partAreaMm2", round2(partArea));
        result.put("sheetAreaMm2", round2(sheetArea));
        result.put("totalWeightKg", round4(sheetWeight * sheets.size()));
        result.set("layouts", layouts);
        result.put("algorithm", "bottom-left-rect");
        result.put("engine", "local");
        ArrayNode warnArray = AgentPayloads.array();
        warnings.forEach(warnArray::add);
        result.set("warnings", warnArray);

        return AgentResponse.success(result);
    }

    /** 取轮廓外接矩形 [宽, 高]（坐标 mm）。 */
    private double[] bboxOf(JsonNode outer) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (JsonNode pt : outer) {
            double x = pt.path(0).asDouble();
            double y = pt.path(1).asDouble();
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        if (minX > maxX || minY > maxY) {
            return new double[]{0D, 0D};
        }
        return new double[]{maxX - minX, maxY - minY};
    }

    private double round2(double v) {
        return Math.round(v * 100.0d) / 100.0d;
    }

    private double round4(double v) {
        return Math.round(v * 10000.0d) / 10000.0d;
    }

    /** 零件实例（外接矩形）。 */
    private static final class PartInstance {
        private final String id;
        private final String name;
        private final int seq;
        private final double widthMm;
        private final double heightMm;
        private final boolean allowRotate;

        private PartInstance(String id, String name, int seq, double widthMm, double heightMm, boolean allowRotate) {
            this.id = id;
            this.name = name;
            this.seq = seq;
            this.widthMm = widthMm;
            this.heightMm = heightMm;
            this.allowRotate = allowRotate;
        }

        private double area() {
            return widthMm * heightMm;
        }
    }

    /** 单张板的矩形装箱状态。 */
    private final class LayoutSheet {
        private final int index;
        private final double lengthMm;
        private final double widthMm;
        private final double thicknessMm;
        private final double margin;
        private final List<PlacedRect> placed = new ArrayList<>();
        private final ArrayNode placements = AgentPayloads.array();

        private LayoutSheet(int index, double lengthMm, double widthMm, double thicknessMm, double margin) {
            this.index = index;
            this.lengthMm = lengthMm;
            this.widthMm = widthMm;
            this.thicknessMm = thicknessMm;
            this.margin = margin;
        }

        private boolean tryPlace(PartInstance inst, double kerf, double spacing) {
            double pad = kerf / 2.0D + spacing / 2.0D;
            double[][] rotations = inst.allowRotate
                    ? new double[][]{{inst.widthMm, inst.heightMm}, {inst.heightMm, inst.widthMm}}
                    : new double[][]{{inst.widthMm, inst.heightMm}};
            for (double[] size : rotations) {
                double w = size[0] + pad * 2;
                double h = size[1] + pad * 2;
                for (double[] pt : candidates()) {
                    double x = pt[0];
                    double y = pt[1];
                    if (x + w > lengthMm - margin + 1e-6 || y + h > widthMm - margin + 1e-6) {
                        continue;
                    }
                    if (overlaps(x, y, w, h)) {
                        continue;
                    }
                    boolean rotated = size[0] != inst.widthMm || size[1] != inst.heightMm;
                    placed.add(new PlacedRect(x, y, w, h));
                    ObjectNode item = AgentPayloads.object();
                    item.put("partId", inst.id);
                    item.put("name", inst.name);
                    item.put("seq", inst.seq);
                    item.put("rotation", rotated ? 90 : 0);
                    item.put("xMm", round2(x + pad));
                    item.put("yMm", round2(y + pad));
                    item.put("lengthMm", round2(size[0]));
                    item.put("widthMm", round2(size[1]));
                    item.put("areaMm2", round2(inst.area()));
                    placements.add(item);
                    return true;
                }
            }
            return false;
        }

        /** Bottom-Left 候选点：板内左下角 + 已放矩形右上/左上/右下角。 */
        private List<double[]> candidates() {
            List<double[]> pts = new ArrayList<>();
            pts.add(new double[]{margin, margin});
            for (PlacedRect r : placed) {
                pts.add(new double[]{r.x + r.w, r.y});
                pts.add(new double[]{r.x + r.w, r.y + r.h});
                pts.add(new double[]{r.x, r.y + r.h});
                pts.add(new double[]{margin, r.y + r.h});
                pts.add(new double[]{r.x + r.w, margin});
            }
            pts.sort(Comparator.comparingDouble((double[] p) -> p[1]).thenComparingDouble(p -> p[0]));
            return pts;
        }

        private boolean overlaps(double x, double y, double w, double h) {
            for (PlacedRect r : placed) {
                boolean separated = x >= r.x + r.w - 1e-6 || r.x >= x + w - 1e-6
                        || y >= r.y + r.h - 1e-6 || r.y >= y + h - 1e-6;
                if (!separated) {
                    return true;
                }
            }
            return false;
        }

        private double usedArea() {
            double area = 0D;
            for (JsonNode p : placements) {
                area += p.path("areaMm2").asDouble();
            }
            return area;
        }

        private ObjectNode toJson() {
            ObjectNode node = AgentPayloads.object();
            node.put("sheetIndex", index);
            node.put("sheetNo", "S" + (index + 1));
            node.put("lengthMm", lengthMm);
            node.put("widthMm", widthMm);
            node.put("thicknessMm", thicknessMm);
            node.put("usedAreaMm2", round2(usedArea()));
            node.put("areaMm2", round2(lengthMm * widthMm));
            node.put("utilization", lengthMm * widthMm > 0 ? round4(usedArea() / (lengthMm * widthMm)) : 0D);
            node.set("placements", placements);
            // 本地实现只做矩形装箱，不输出真实余料轮廓（云函数版可输出）
            node.set("remnant", AgentPayloads.array());
            return node;
        }
    }

    /** 已放置矩形（含外扩边距）。 */
    private static final class PlacedRect {
        private final double x;
        private final double y;
        private final double w;
        private final double h;

        private PlacedRect(double x, double y, double w, double h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }
}
