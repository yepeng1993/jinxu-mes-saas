package com.jinxu.mes.service;

import com.jinxu.mes.assembler.MaterialAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.dto.MaterialSaveDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MaterialVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 物料服务单元测试（Mockito，不依赖 Spring / DB）
 * 覆盖：板材吨↔张换算、板材自动单重、编码唯一性、租户隔离
 */
@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    private MaterialMapper materialMapper;

    @Mock
    private MaterialAssembler materialAssembler;

    @InjectMocks
    private MaterialService materialService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private MaterialDO plate(BigDecimal sheetWeight, BigDecimal tonToSheet) {
        MaterialDO m = new MaterialDO();
        m.setId(10L);
        m.setTenantId(1L);
        m.setMaterialCode("PLATE-1");
        m.setIsPlate(true);
        m.setSheetWeight(sheetWeight);
        m.setTonToSheet(tonToSheet);
        return m;
    }

    @Test
    @DisplayName("吨→张换算：张数 = 吨 × 吨张系数")
    void tonToSheet_ok() {
        when(materialMapper.selectById(10L)).thenReturn(plate(new BigDecimal("15.700"), new BigDecimal("63.69")));
        BigDecimal sheets = materialService.tonToSheet(10L, new BigDecimal("2"));
        assertEquals(0, new BigDecimal("127.38").compareTo(sheets));
    }

    @Test
    @DisplayName("吨→张换算：物料不存在抛业务异常")
    void tonToSheet_materialMissing() {
        when(materialMapper.selectById(99L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> materialService.tonToSheet(99L, BigDecimal.ONE));
        assertEquals("物料不存在", ex.getMessage());
    }

    @Test
    @DisplayName("吨→张换算：非板材物料抛业务异常")
    void tonToSheet_notPlate() {
        MaterialDO m = plate(null, null);
        m.setIsPlate(false);
        when(materialMapper.selectById(10L)).thenReturn(m);
        assertThrows(BizException.class, () -> materialService.tonToSheet(10L, BigDecimal.ONE));
    }

    @Test
    @DisplayName("张→吨换算：吨数 = 张 × 单张重量(kg) / 1000")
    void sheetToTon_ok() {
        when(materialMapper.selectById(10L)).thenReturn(plate(new BigDecimal("15.700"), new BigDecimal("63.69")));
        BigDecimal tons = materialService.sheetToTon(10L, new BigDecimal("100"));
        assertEquals(0, new BigDecimal("1.5700").compareTo(tons));
    }

    @Test
    @DisplayName("新增板材：自动计算单张重量并对缺省密度取钢默认 7.85")
    void save_plate_autoCalc() {
        MaterialSaveDTO dto = new MaterialSaveDTO();
        dto.setMaterialCode("PLATE-NEW");
        dto.setIsPlate(true);

        MaterialDO toSave = new MaterialDO();
        toSave.setMaterialCode("PLATE-NEW");
        toSave.setIsPlate(true);
        toSave.setThicknessMm(new BigDecimal("1"));
        toSave.setWidthMm(new BigDecimal("1000"));
        toSave.setLengthMm(new BigDecimal("2000"));

        when(materialAssembler.toDO(dto)).thenReturn(toSave);
        when(materialMapper.selectCount(any())).thenReturn(0L);
        when(materialAssembler.toVO(any())).thenReturn(new MaterialVO());

        materialService.save(dto);

        assertEquals(0, new BigDecimal("7.85").compareTo(toSave.getDensity()));
        assertNotNull(toSave.getSheetWeight());
        // 1mm × 1000mm × 2000mm × 7.85 / 1e6 = 15.7 kg
        assertEquals(0, new BigDecimal("15.700").compareTo(toSave.getSheetWeight()));
        assertNotNull(toSave.getTonToSheet());
    }

    @Test
    @DisplayName("新增物料：编码重复抛业务异常")
    void save_duplicateCode() {
        MaterialSaveDTO dto = new MaterialSaveDTO();
        dto.setMaterialCode("M-DUP");

        MaterialDO toSave = new MaterialDO();
        toSave.setMaterialCode("M-DUP");
        toSave.setIsPlate(false);

        when(materialAssembler.toDO(dto)).thenReturn(toSave);
        when(materialMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> materialService.save(dto));
        assertTrue(ex.getMessage().contains("物料编码已存在"));
    }

    @Test
    @DisplayName("详情：跨租户访问抛业务异常")
    void getById_tenantMismatch() {
        MaterialDO other = plate(null, null);
        other.setTenantId(2L);
        when(materialMapper.selectById(10L)).thenReturn(other);
        assertThrows(BizException.class, () -> materialService.getById(10L));
    }
}
