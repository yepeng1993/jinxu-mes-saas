package com.jinxu.mes.controller.pda;

import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.PdaReportDTO;
import com.jinxu.mes.dto.PdaStockDTO;
import com.jinxu.mes.service.PdaService;
import com.jinxu.mes.service.WageRecordService;
import com.jinxu.mes.vo.MyWageVO;
import com.jinxu.mes.vo.OrderReportVO;
import com.jinxu.mes.vo.PdaResolveVO;
import com.jinxu.mes.vo.PdaTaskVO;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ★ PDA 扫码 Controller（手持终端 / H5）
 * <p>仅做参数接收与结果包装，业务逻辑全部委托 {@link PdaService}。</p>
 */
@Tag(name = "PDA 扫码", description = "手持终端 / H5：条码解析、待办任务、报工、扫码出入库")
@RestController
@RequestMapping("/pda")
@RequiredArgsConstructor
public class PdaController {

    private final PdaService pdaService;
    private final WageRecordService wageRecordService;

    /**
     * 扫码解析条码
     *
     * @param code 扫码内容
     */
    @Operation(summary = "扫码解析条码")
    @GetMapping("/resolve")
    public R<PdaResolveVO> resolve(@RequestParam String code) {
        return R.ok(pdaService.resolve(code));
    }

    /**
     * 我的待办任务
     */
    @Operation(summary = "我的待办任务")
    @GetMapping("/my-tasks")
    public R<List<PdaTaskVO>> myTasks() {
        return R.ok(pdaService.myTasks());
    }

    /**
     * 领取任务
     * <p>把「无主 + 待接收、前道未阻塞」的任务领取到当前登录用户；领取后即可开工/报工。
     * 并发领取同一任务时仅一人成功，其余提示「已被他人领取」。</p>
     *
     * @param taskId 派工任务ID
     */
    @Operation(summary = "领取任务")
    @PostMapping("/task/{taskId}/claim")
    public R<PdaTaskVO> claimTask(@PathVariable Long taskId) {
        return R.ok(pdaService.claimTask(taskId));
    }

    /**
     * 开工
     * <p>默认校验前道工序完工联锁；{@code force=true} 时强制开工（须填写原因，且仅限管理员/负责人）。</p>
     *
     * @param taskId      派工任务ID
     * @param force       是否强制开工（越过前道联锁）
     * @param forceReason 强制开工原因（force=true 时必填）
     */
    @Operation(summary = "任务开工")
    @PostMapping("/task/{taskId}/start")
    public R<PdaTaskVO> startTask(@PathVariable Long taskId,
                                  @RequestParam(defaultValue = "false") boolean force,
                                  @RequestParam(required = false) String forceReason) {
        return R.ok(pdaService.startTask(taskId, force, forceReason));
    }

    /**
     * 完工报工
     *
     * @param taskId 派工任务ID
     * @param body   报工数量
     */
    @Operation(summary = "任务完工报工")
    @PostMapping("/task/{taskId}/finish")
    public R<OrderReportVO> finishTask(@PathVariable Long taskId, @Valid @RequestBody PdaReportDTO body) {
        return R.ok(pdaService.finishTask(taskId, body));
    }

    /**
     * 扫码报工
     *
     * @param body 报工请求（code + 数量）
     */
    @Operation(summary = "扫码报工")
    @PostMapping("/report")
    public R<OrderReportVO> report(@Valid @RequestBody PdaReportDTO body) {
        return R.ok(pdaService.report(body));
    }

    /**
     * 扫码入库
     *
     * @param body 入库请求
     */
    @Operation(summary = "扫码入库")
    @PostMapping("/stock-in")
    public R<?> stockIn(@Valid @RequestBody PdaStockDTO body) {
        return R.ok(pdaService.stockIn(body));
    }

    /**
     * 扫码领料出库
     *
     * @param body 出库请求
     */
    @Operation(summary = "扫码领料出库")
    @PostMapping("/stock-out")
    public R<?> stockOut(@Valid @RequestBody PdaStockDTO body) {
        return R.ok(pdaService.stockOut(body));
    }

    /**
     * 获取工单二维码内容（码值字符串）
     *
     * @param orderId 工单ID
     */
    @Operation(summary = "获取工单二维码内容")
    @GetMapping("/qrcode/order/{orderId}")
    public R<String> orderQrCode(@PathVariable Long orderId) {
        return R.ok(pdaService.orderQrCode(orderId));
    }

    /**
     * 我的计件工资（按月汇总 + 明细，取当前登录用户）
     *
     * @param period 工资期间（yyyy-MM），为空时取当前月
     */
    @Operation(summary = "我的计件工资（H5）")
    @GetMapping("/my-wage")
    public R<MyWageVO> myWage(@RequestParam(required = false) String period) {
        return R.ok(wageRecordService.myWage(StpUtil.getLoginIdAsLong(), period));
    }
}
