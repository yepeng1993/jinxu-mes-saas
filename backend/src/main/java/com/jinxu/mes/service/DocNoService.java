package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.common.util.DateUtils;
import com.jinxu.mes.entity.DocNoRuleDO;
import com.jinxu.mes.mapper.DocNoRuleMapper;
import com.jinxu.mes.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * 单号生成统一服务。
 * <p>
 * 原入库/出库/外协发料/外协回料等业务各自维护一份完全同构的 {@code generateDocNo()}：
 * 先查 {@code t_doc_no_rule}（doc_type 维度），命中则前缀+日期+定长序号并自增；
 * 未命中则按「默认前缀+yyyyMMdd」对业务表取当日最大序号兜底。
 * 此处将其抽取为单一入口，各业务只需传入 doc_type、默认前缀、兜底表名。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class DocNoService {

    private static final int DEFAULT_SEQ_LENGTH = 4;

    private final DocNoRuleMapper docNoRuleMapper;
    private final JdbcTemplate jdbcTemplate;

    /**
     * 生成业务单号。
     *
     * @param docType       单号类型（对应 t_doc_no_rule.doc_type）
     * @param defaultPrefix 无规则时的默认前缀，如 RK/CK/FL/HL
     * @param fallbackTable 无规则时用于取当日最大序号的业务表名（编译期常量，非外部输入）
     * @return 生成的单号
     */
    public String generate(String docType, String defaultPrefix, String fallbackTable) {
        Long tenantId = TenantContext.getTenantId();

        DocNoRuleDO rule = docNoRuleMapper.selectOne(new QueryWrapper<DocNoRuleDO>()
                .eq("tenant_id", tenantId)
                .eq("doc_type", docType)
                .last("LIMIT 1"));
        if (rule != null) {
            String prefix = isBlank(rule.getPrefix()) ? defaultPrefix : rule.getPrefix();
            String pattern = isBlank(rule.getDatePattern()) ? DateUtils.PATTERN_COMPACT_DATE : rule.getDatePattern();
            int seqLen = (rule.getSeqLength() == null || rule.getSeqLength() <= 0)
                    ? DEFAULT_SEQ_LENGTH : rule.getSeqLength();
            long next = (rule.getCurrentSeq() == null ? 0L : rule.getCurrentSeq()) + 1L;
            rule.setCurrentSeq(next);
            docNoRuleMapper.updateById(rule);
            String date = DateUtils.format(LocalDate.now(), pattern);
            return prefix + date + String.format("%0" + seqLen + "d", next);
        }

        // 兜底：默认前缀 + yyyyMMdd，对业务表取当日最大序号 + 1
        String todayPrefix = defaultPrefix + DateUtils.todayCompact();
        Integer seq = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(doc_no, LENGTH(?) + 1) AS INTEGER)),0) " +
                        "FROM " + fallbackTable + " WHERE tenant_id = ? AND doc_no LIKE ?",
                Integer.class, todayPrefix, tenantId, todayPrefix + "%");
        return todayPrefix + String.format("%04d", (seq == null ? 0 : seq) + 1);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
