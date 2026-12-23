<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="维修内容"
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
        <el-table-column prop="moldName" label="模具" width="180" />
        <el-table-column prop="repairDate" label="维修日期" width="120" />
        <el-table-column prop="repairContent" label="维修内容" show-overflow-tooltip />
        <el-table-column label="维修费用" width="120">
          <template #default="{ row }">{{ row.repairCost ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="完成时间" width="180">
          <template #default="{ row }">
            <el-tag v-if="row.doneAt" type="success">{{ row.doneAt }}</el-tag>
            <el-tag v-else type="warning">维修中</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="danger" @click="del(row)">删除</el-button>
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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
      :title="isEdit ? '编辑修模记录' : '新增修模记录'"
      width="620px"
    >
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="模具" prop="moldId">
          <el-select v-model="form.moldId" placeholder="选择模具" filterable style="width: 100%">
            <el-option
              v-for="m in moldOptions"
              :key="m.id"
              :label="`${m.moldCode} ${m.moldName}`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="维修日期" prop="repairDate">
          <el-date-picker
            v-model="form.repairDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="维修内容" prop="repairContent">
          <el-input v-model="form.repairContent" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="维修费用" prop="repairCost">
          <el-input-number v-model="form.repairCost" :min="0" :precision="2" :step="100" />
        </el-form-item>
        <el-form-item label="完成时间" prop="doneAt">
          <el-date-picker
            v-model="form.doneAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="为空表示维修中"
            style="width: 100%"
          />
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

    <DocDetailDrawer
      v-model="detailVisible"
      title="模具维修详情"
      :biz-type="FLOW_BIZ_TYPE.MOLD_REPAIR"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { moldRepairApi, moldApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalNumber, dateNotBefore } from '@/utils/validate'
import { FLOW_BIZ_TYPE } from '@/constants/dict'
import dayjs from 'dayjs'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const moldOptions = ref([])

const detailVisible = ref(false)
const detailBizId = ref(null)

/**
 * 打开详情抽屉（无明细，仅展示操作日志）
 * @param {object} row 当前行
 */
function openDetail(row) {
  detailBizId.value = row.id
  detailVisible.value = true
}

const form = reactive({
  id: null,
  moldId: null,
  repairDate: '',
  repairContent: '',
  repairCost: null,
  doneAt: null,
  remark: ''
})

const rules = {
  moldId: [{ required: true, message: '请选择模具' }],
  repairDate: [{ required: true, message: '维修日期必填' }],
  repairContent: [{ required: true, message: '维修内容必填' }],
  // 维修费用：非负、2 位小数（留空放行）
  repairCost: [optionalNumber({ min: 0, scale: 2 })],
  // 完成时间不得早于维修日期（留空放行）
  doneAt: [dateNotBefore(() => form.repairDate, '维修日期')]
}

async function load() {
  loading.value = true
  try {
    page.value = await moldRepairApi.page(filter)
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  moldOptions.value = (await moldApi.options()) || []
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
      moldId: row.moldId,
      repairDate: row.repairDate,
      repairContent: row.repairContent,
      repairCost: row.repairCost,
      doneAt: row.doneAt,
      remark: row.remark
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      moldId: null,
      repairDate: dayjs().format('YYYY-MM-DD'),
      repairContent: '',
      repairCost: null,
      doneAt: null,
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
    await moldRepairApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm('确定删除该修模记录？', '提示', { type: 'warning' })
  await moldRepairApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(() => {
  loadOptions()
  load()
})
</script>
