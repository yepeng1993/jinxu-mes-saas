<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="编码/名称"
            clearable
            style="width: 200px"
            @keyup.enter="load"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openForm()">新增</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="supplierCode" label="供应商编码" width="150" />
        <el-table-column
          prop="supplierName"
          label="供应商名称"
          min-width="180"
          show-overflow-tooltip
        />
        <el-table-column label="供应类型" width="120">
          <template #default="{ row }">
            {{ supplyTypeText(row.supplyType) }}
          </template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" width="110" />
        <el-table-column prop="contactPhone" label="联系电话" width="140" />
        <el-table-column prop="contactEmail" label="邮箱" min-width="160" show-overflow-tooltip />
        <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="danger" @click="del(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        style="margin-top: 16px; justify-content: flex-end; display: flex"
        :current-page="filter.page"
        :page-size="filter.pageSize"
        :total="page?.total ?? 0"
        layout="total, prev, pager, next"
        @current-change="
          p => {
            filter.page = p
            load()
          }
        "
      />
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑供应商' : '新增供应商'" width="620px">
      <el-form ref="formRef" :model="form" label-width="100px" :rules="rules">
        <el-form-item label="供应商编码" prop="supplierCode">
          <el-input v-model="form.supplierCode" placeholder="如 SUP-001" />
        </el-form-item>
        <el-form-item label="供应商名称" prop="supplierName">
          <el-input v-model="form.supplierName" />
        </el-form-item>
        <el-form-item label="供应类型">
          <el-select v-model="form.supplyType" placeholder="请选择" clearable style="width: 100%">
            <el-option
              v-for="opt in SUPPLY_TYPE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="form.contactName" />
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" placeholder="手机号或带区号座机" />
        </el-form-item>
        <el-form-item label="联系邮箱" prop="contactEmail">
          <el-input v-model="form.contactEmail" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="form.address" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { supplierApi } from '@/api'
import { optionalEmail, optionalPhone } from '@/utils/validate'
import dayjs from 'dayjs'

/** 供应类型（对齐后端 supply_type） */
const SUPPLY_TYPE_OPTIONS = [
  { value: 'RAW_MATERIAL', label: '原材料' },
  { value: 'OUTSOURCING', label: '外协' },
  { value: 'MOLD', label: '模具' }
]

const supplyTypeText = type => SUPPLY_TYPE_OPTIONS.find(o => o.value === type)?.label ?? '-'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)

const emptyForm = () => ({
  id: null,
  supplierCode: 'SUP-' + dayjs().format('HHmmss'),
  supplierName: '',
  contactName: '',
  contactPhone: '',
  contactEmail: '',
  address: '',
  supplyType: '',
  remark: ''
})

const form = reactive(emptyForm())

const rules = {
  supplierCode: [{ required: true, message: '供应商编码必填', trigger: 'blur' }],
  supplierName: [{ required: true, message: '供应商名称必填', trigger: 'blur' }],
  contactPhone: [optionalPhone()],
  contactEmail: [optionalEmail()]
}

async function load() {
  loading.value = true
  try {
    page.value = await supplierApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.page = 1
  load()
}

function openForm(row) {
  if (row) {
    Object.assign(form, emptyForm(), row, { id: row.id })
    isEdit.value = true
  } else {
    Object.assign(form, emptyForm())
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await supplierApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除「${row.supplierName}」？`, '提示', { type: 'warning' })
  await supplierApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>
