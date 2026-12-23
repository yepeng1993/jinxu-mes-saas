<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="用户名/姓名"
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
        <el-table-column prop="username" label="用户名" width="140" />
        <el-table-column prop="realName" label="姓名" width="140" />
        <el-table-column label="角色" width="120">
          <template #default="{ row }">
            {{ roleTypeText(row.roleType) }}
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="140" />
        <el-table-column prop="email" label="邮箱" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="userStatusTag(row.status)">{{ userStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="warning" @click="resetPwd(row)">重置密码</el-button>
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
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑用户' : '新增用户'" width="560px">
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="如 zhangsan" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="isEdit ? '留空表示不修改' : '请输入初始密码'"
          />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.realName" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleType" placeholder="请选择" clearable style="width: 100%">
            <el-option
              v-for="opt in ROLE_TYPE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option
              v-for="opt in USER_STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="用户详情"
      :biz-type="FLOW_BIZ_TYPE.SYS_USER"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { userApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import {
  USER_STATUS,
  USER_STATUS_OPTIONS,
  ROLE_TYPE_OPTIONS,
  FLOW_BIZ_TYPE,
  userStatusText,
  userStatusTag,
  roleTypeText
} from '@/constants/dict'
import { optionalPhone, optionalEmail } from '@/utils/validate'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)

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

const emptyForm = () => ({
  id: null,
  username: '',
  password: '',
  realName: '',
  roleType: '',
  phone: '',
  email: '',
  status: USER_STATUS.ENABLED
})

const form = reactive(emptyForm())

const rules = computed(() => ({
  username: [{ required: true, message: '用户名必填' }],
  password: isEdit.value ? [] : [{ required: true, message: '密码必填' }],
  phone: [optionalPhone()],
  email: [optionalEmail()]
}))

async function load() {
  loading.value = true
  try {
    page.value = await userApi.page(filter)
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
    Object.assign(form, emptyForm(), row, { id: row.id, password: '' })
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
    await userApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function resetPwd(row) {
  const { value } = await ElMessageBox.prompt(`重置「${row.username}」的密码`, '重置密码', {
    inputType: 'password',
    inputPlaceholder: '请输入新密码',
    inputValidator: v => (v ? true : '密码必填')
  })
  await userApi.resetPassword(row.id, value)
  ElMessage.success('密码已重置')
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除「${row.username}」？`, '提示', { type: 'warning' })
  await userApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>
