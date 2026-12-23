<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="费用期间，如 2026-11"
            clearable
            style="width: 200px"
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
        <el-table-column prop="period" label="费用期间" width="140" />
        <el-table-column label="费用类别" width="140">
          <template #default="{ row }">{{ overheadCategoryText(row.category) }}</template>
        </el-table-column>
        <el-table-column prop="amount" label="金额" width="160" />
        <el-table-column label="分摊规则" width="140">
          <template #default="{ row }">{{ allocateRuleText(row.allocateRule) }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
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
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑制造费用' : '新增制造费用'"
      width="560px"
    >
      <el-form ref="formRef" :model="form" label-width="100px" :rules="rules">
        <el-form-item label="费用期间" prop="period">
          <el-date-picker
            v-model="form.period"
            type="month"
            value-format="YYYY-MM"
            placeholder="选择月份"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="费用类别" prop="category">
          <el-select v-model="form.category" placeholder="选择类别" style="width: 100%">
            <el-option
              v-for="opt in OVERHEAD_CATEGORY_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="金额" prop="amount">
          <el-input-number
            v-model="form.amount"
            :min="0"
            :precision="2"
            :step="1000"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="分摊规则" prop="allocateRule">
          <el-select v-model="form.allocateRule" placeholder="选择规则" style="width: 100%">
            <el-option
              v-for="opt in ALLOCATE_RULE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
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
import { mfgOverheadApi } from '@/api'
import {
  overheadCategoryText,
  OVERHEAD_CATEGORY_OPTIONS,
  allocateRuleText,
  ALLOCATE_RULE_OPTIONS
} from '@/constants/dict'
import { optionalNumber } from '@/utils/validate'
import dayjs from 'dayjs'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)

const form = reactive({
  id: null,
  period: '',
  category: '',
  amount: null,
  allocateRule: 'EQUAL',
  remark: ''
})

const rules = {
  period: [{ required: true, message: '费用期间必填' }],
  category: [{ required: true, message: '请选择费用类别' }],
  amount: [{ required: true, message: '金额必填' }, optionalNumber({ min: 0, scale: 2 })],
  allocateRule: [{ required: true, message: '请选择分摊规则' }]
}

async function load() {
  loading.value = true
  try {
    page.value = await mfgOverheadApi.page(filter)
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
    Object.assign(form, {
      id: row.id,
      period: row.period,
      category: row.category,
      amount: row.amount != null ? Number(row.amount) : null,
      allocateRule: row.allocateRule,
      remark: row.remark
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      period: dayjs().format('YYYY-MM'),
      category: '',
      amount: null,
      allocateRule: 'EQUAL',
      remark: ''
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await mfgOverheadApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm('确定删除该制造费用记录？', '提示', { type: 'warning' })
  await mfgOverheadApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>
