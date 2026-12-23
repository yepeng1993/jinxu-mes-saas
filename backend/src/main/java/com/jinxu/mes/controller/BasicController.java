package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.CustomerSaveDTO;
import com.jinxu.mes.dto.ProcessSaveDTO;
import com.jinxu.mes.dto.ProductSaveDTO;
import com.jinxu.mes.dto.SupplierSaveDTO;
import com.jinxu.mes.dto.WarehouseSaveDTO;
import com.jinxu.mes.entity.CustomerDO;
import com.jinxu.mes.entity.ProcessDO;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.mapper.CustomerMapper;
import com.jinxu.mes.mapper.ProcessMapper;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.mapper.SupplierMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.service.CustomerService;
import com.jinxu.mes.service.ProcessService;
import com.jinxu.mes.service.ProductService;
import com.jinxu.mes.service.SupplierService;
import com.jinxu.mes.service.WarehouseService;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.CustomerVO;
import com.jinxu.mes.vo.ProcessVO;
import com.jinxu.mes.vo.ProductVO;
import com.jinxu.mes.vo.SupplierVO;
import com.jinxu.mes.vo.WarehouseVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 基础资料接口（仓库/供应商/工序/产品/客户）
 * 下拉选择用 list 接口 + 管理端 CRUD 接口，均只操作当前租户数据
 *
 * <p><b>鉴权粒度</b>：本控制器同时承载「下拉列表/只读查询」与「维护写操作」。前者被领料、报工、
 * PDA 等页面跨角色使用，不能收紧；后者属管理类操作，仅 ADMIN / BOSS / INTERNAL 可执行
 * （OR 模式：具备其一即可）。故角色校验加在写方法上，而非类上。</p>
 */
@Tag(name = "基础资料", description = "下拉选择与管理端 CRUD：仓库/供应商/工序/产品/客户")
@RestController
@RequestMapping("/basic")
@RequiredArgsConstructor
public class BasicController {

    private final WarehouseMapper warehouseMapper;
    private final SupplierMapper supplierMapper;
    private final ProcessMapper processMapper;
    private final ProductMapper productMapper;
    private final CustomerMapper customerMapper;
    private final BasicAssembler basicAssembler;

    private final WarehouseService warehouseService;
    private final SupplierService supplierService;
    private final ProcessService processService;
    private final ProductService productService;
    private final CustomerService customerService;

    /* ==================== 下拉列表 ==================== */

    @Operation(summary = "仓库列表")
    @GetMapping("/warehouse/list")
    public R<List<WarehouseVO>> warehouses() {
        return R.ok(basicAssembler.toWarehouseVOList(warehouseMapper.selectList(
                new QueryWrapper<WarehouseDO>().eq("tenant_id", TenantContext.getTenantId()))));
    }

    @Operation(summary = "供应商列表")
    @GetMapping("/supplier/list")
    public R<List<SupplierVO>> suppliers() {
        return R.ok(basicAssembler.toSupplierVOList(supplierMapper.selectList(
                new QueryWrapper<SupplierDO>().eq("tenant_id", TenantContext.getTenantId()))));
    }

    @Operation(summary = "工序列表")
    @GetMapping("/process/list")
    public R<List<ProcessVO>> processes() {
        return R.ok(basicAssembler.toProcessVOList(processMapper.selectList(
                new QueryWrapper<ProcessDO>().eq("tenant_id", TenantContext.getTenantId()))));
    }

    @Operation(summary = "产品列表")
    @GetMapping("/product/list")
    public R<List<ProductVO>> products() {
        return R.ok(basicAssembler.toProductVOList(productMapper.selectList(
                new QueryWrapper<ProductDO>().eq("tenant_id", TenantContext.getTenantId()))));
    }

    @Operation(summary = "客户列表")
    @GetMapping("/customer/list")
    public R<List<CustomerVO>> customers() {
        return R.ok(basicAssembler.toCustomerVOList(customerMapper.selectList(
                new QueryWrapper<CustomerDO>().eq("tenant_id", TenantContext.getTenantId()))));
    }

    /* ==================== 仓库 CRUD ==================== */

    @Operation(summary = "仓库分页查询")
    @GetMapping("/warehouse/page")
    public R<PageResult<WarehouseVO>> warehousePage(@RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "20") long pageSize,
                                                    @RequestParam(required = false) String keyword) {
        return R.ok(warehouseService.page(page, pageSize, keyword));
    }

    @Operation(summary = "仓库详情")
    @GetMapping("/warehouse/{id}")
    public R<WarehouseVO> warehouseGet(@PathVariable Long id) {
        return R.ok(warehouseService.getById(id));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "仓库新增或更新")
    @PostMapping("/warehouse")
    public R<WarehouseVO> warehouseSave(@Valid @RequestBody WarehouseSaveDTO dto) {
        return R.ok(warehouseService.save(dto));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "仓库删除")
    @DeleteMapping("/warehouse/{id}")
    public R<Void> warehouseDelete(@PathVariable Long id) {
        warehouseService.delete(id);
        return R.ok();
    }

    /* ==================== 供应商 CRUD ==================== */

    @Operation(summary = "供应商分页查询")
    @GetMapping("/supplier/page")
    public R<PageResult<SupplierVO>> supplierPage(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "20") long pageSize,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(supplierService.page(page, pageSize, keyword));
    }

    @Operation(summary = "供应商详情")
    @GetMapping("/supplier/{id}")
    public R<SupplierVO> supplierGet(@PathVariable Long id) {
        return R.ok(supplierService.getById(id));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "供应商新增或更新")
    @PostMapping("/supplier")
    public R<SupplierVO> supplierSave(@Valid @RequestBody SupplierSaveDTO dto) {
        return R.ok(supplierService.save(dto));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "供应商删除")
    @DeleteMapping("/supplier/{id}")
    public R<Void> supplierDelete(@PathVariable Long id) {
        supplierService.delete(id);
        return R.ok();
    }

    /* ==================== 工序 CRUD ==================== */

    @Operation(summary = "工序分页查询")
    @GetMapping("/process/page")
    public R<PageResult<ProcessVO>> processPage(@RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "20") long pageSize,
                                                @RequestParam(required = false) String keyword) {
        return R.ok(processService.page(page, pageSize, keyword));
    }

    @Operation(summary = "工序详情")
    @GetMapping("/process/{id}")
    public R<ProcessVO> processGet(@PathVariable Long id) {
        return R.ok(processService.getById(id));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "工序新增或更新")
    @PostMapping("/process")
    public R<ProcessVO> processSave(@Valid @RequestBody ProcessSaveDTO dto) {
        return R.ok(processService.save(dto));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "工序删除")
    @DeleteMapping("/process/{id}")
    public R<Void> processDelete(@PathVariable Long id) {
        processService.delete(id);
        return R.ok();
    }

    /* ==================== 产品 CRUD ==================== */

    @Operation(summary = "产品分页查询")
    @GetMapping("/product/page")
    public R<PageResult<ProductVO>> productPage(@RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "20") long pageSize,
                                                @RequestParam(required = false) String keyword) {
        return R.ok(productService.page(page, pageSize, keyword));
    }

    @Operation(summary = "产品详情")
    @GetMapping("/product/{id}")
    public R<ProductVO> productGet(@PathVariable Long id) {
        return R.ok(productService.getById(id));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "产品新增或更新")
    @PostMapping("/product")
    public R<ProductVO> productSave(@Valid @RequestBody ProductSaveDTO dto) {
        return R.ok(productService.save(dto));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "产品删除")
    @DeleteMapping("/product/{id}")
    public R<Void> productDelete(@PathVariable Long id) {
        productService.delete(id);
        return R.ok();
    }

    /* ==================== 客户 CRUD ==================== */

    @Operation(summary = "客户分页查询")
    @GetMapping("/customer/page")
    public R<PageResult<CustomerVO>> customerPage(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "20") long pageSize,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(customerService.page(page, pageSize, keyword));
    }

    @Operation(summary = "客户详情")
    @GetMapping("/customer/{id}")
    public R<CustomerVO> customerGet(@PathVariable Long id) {
        return R.ok(customerService.getById(id));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "客户新增或更新")
    @PostMapping("/customer")
    public R<CustomerVO> customerSave(@Valid @RequestBody CustomerSaveDTO dto) {
        return R.ok(customerService.save(dto));
    }

    @SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
    @Operation(summary = "客户删除")
    @DeleteMapping("/customer/{id}")
    public R<Void> customerDelete(@PathVariable Long id) {
        customerService.delete(id);
        return R.ok();
    }
}
