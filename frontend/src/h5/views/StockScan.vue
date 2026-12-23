<template>
  <div class="h5-page">
    <el-tabs v-model="activeTab" stretch>
      <el-tab-pane label="扫码入库" name="in" />
      <el-tab-pane label="扫码出库" name="out" />
    </el-tabs>

    <el-card shadow="never" class="scan-card">
      <el-input
        v-model="scanCode"
        placeholder="扫描物料 / 仓库条码，如 MT:MAT-001"
        clearable
        @keyup.enter="handleResolve"
      >
        <template #append>
          <el-button :loading="resolving" @click="handleResolve">解析</el-button>
        </template>
      </el-input>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px" class="stock-form">
        <el-form-item label="物料编码" prop="materialCode" required>
          <el-input v-model="form.materialCode" placeholder="物料编码" />
        </el-form-item>
        <el-form-item label="仓库编码" prop="warehouseCode" required>
          <el-input v-model="form.warehouseCode" placeholder="仓库编码，如 WH-RM" />
        </el-form-item>
        <el-form-item label="库位编码" prop="locCode">
          <el-input v-model="form.locCode" placeholder="选填" />
        </el-form-item>
        <el-form-item label="数量" prop="quantity" required>
          <el-input-number
            v-model="form.quantity"
            :min="0.01"
            :precision="2"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="批次号" prop="batchNo">
          <el-input v-model="form.batchNo" placeholder="选填" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            {{ activeTab === 'in' ? '确认入库' : '确认出库' }}
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { pdaApi } from '@/api'
import { optionalCode, optionalPositive } from '@/utils/validate'
import { CODE_TYPE, codeTypeText } from '@/constants/dict'

const activeTab = ref('in')
const scanCode = ref('')
const resolving = ref(false)
const submitting = ref(false)
const formRef = ref()
const form = reactive({
  materialCode: '',
  warehouseCode: '',
  locCode: '',
  quantity: 1,
  batchNo: ''
})

// 表单校验：编码类不含空格与中文，数量大于 0
const rules = {
  materialCode: [
    { required: true, message: '请填写物料编码', trigger: 'blur' },
    optionalCode('物料编码不能包含空格或中文')
  ],
  warehouseCode: [
    { required: true, message: '请填写仓库编码', trigger: 'blur' },
    optionalCode('仓库编码不能包含空格或中文')
  ],
  locCode: [optionalCode('库位编码不能包含空格或中文')],
  quantity: [
    { required: true, message: '请填写数量', trigger: 'change' },
    optionalPositive('数量必须大于 0')
  ],
  batchNo: [optionalCode('批次号不能包含空格或中文')]
}

/** 把扫码解析结果回填到对应字段 */
function applyResolved(data) {
  if (!data) {
    return
  }
  if (data.codeType === CODE_TYPE.MATERIAL) {
    form.materialCode = data.bizNo
  } else if (data.codeType === CODE_TYPE.WAREHOUSE) {
    form.warehouseCode = data.bizNo
  } else if (data.codeType === CODE_TYPE.LOCATION) {
    form.locCode = data.bizNo
  }
}

async function handleResolve() {
  const value = scanCode.value.trim()
  if (!value) {
    ElMessage.warning('请输入条码')
    return
  }
  resolving.value = true
  try {
    const data = await pdaApi.resolve(value)
    applyResolved(data)
    ElMessage.success(`已识别：${codeTypeText(data.codeType)} ${data.bizNo}`)
  } finally {
    resolving.value = false
  }
}

async function handleSubmit() {
  // 提交中直接忽略再次点击，避免重复出入库
  if (submitting.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const payload = { ...form }
    const res =
      activeTab.value === 'in' ? await pdaApi.stockIn(payload) : await pdaApi.stockOut(payload)
    // 离线队列入队时返回 { queued: true }，提示暂存而非成功
    if (res?.queued) {
      ElMessage.success('已暂存，网络恢复后自动上传')
    } else {
      ElMessage.success(activeTab.value === 'in' ? '入库成功' : '出库成功')
      form.quantity = 1
      form.batchNo = ''
    }
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.scan-card {
  border-radius: 8px;
}
.stock-form {
  margin-top: 12px;
}
</style>
