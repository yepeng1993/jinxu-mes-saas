<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="角色编码/名称"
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
        <el-table-column prop="roleCode" label="角色编码" width="180" />
        <el-table-column prop="roleName" label="角色名称" width="200" />
        <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip />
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
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑角色' : '新增角色'" width="600px">
      <el-form ref="formRef" :model="form" label-width="90px" :rules="rules">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="form.roleCode" placeholder="如 SALES_MANAGER" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="菜单权限">
          <div class="role-tree">
            <el-tree
              ref="treeRef"
              :data="menuTree"
              show-checkbox
              node-key="id"
              :props="{ label: 'menuName', children: 'children' }"
              default-expand-all
            />
          </div>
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
import { ref, reactive, nextTick, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { roleApi } from '@/api'

const filter = reactive({ page: 1, pageSize: 20, keyword: '' })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const treeRef = ref()
const saving = ref(false)
const menuTree = ref([])

const emptyForm = () => ({
  id: null,
  roleCode: '',
  roleName: '',
  description: ''
})

const form = reactive(emptyForm())

const rules = {
  roleCode: [{ required: true, message: '角色编码必填' }],
  roleName: [{ required: true, message: '角色名称必填' }]
}

async function load() {
  loading.value = true
  try {
    page.value = await roleApi.page(filter)
  } finally {
    loading.value = false
  }
}

async function loadMenuTree() {
  if (menuTree.value.length === 0) {
    menuTree.value = await roleApi.menuTree()
  }
}

function reset() {
  filter.keyword = ''
  filter.page = 1
  load()
}

async function openForm(row) {
  await loadMenuTree()
  let menuIds = []
  if (row) {
    const detail = await roleApi.get(row.id)
    Object.assign(form, emptyForm(), detail, { id: row.id })
    menuIds = detail.menuIds ?? []
    isEdit.value = true
  } else {
    Object.assign(form, emptyForm())
    isEdit.value = false
  }
  dialogVisible.value = true
  await nextTick()
  treeRef.value?.setCheckedKeys(menuIds)
}

async function save() {
  await formRef.value.validate()
  const checked = treeRef.value?.getCheckedKeys() ?? []
  const half = treeRef.value?.getHalfCheckedKeys() ?? []
  saving.value = true
  try {
    await roleApi.save({ ...form, menuIds: [...checked, ...half] })
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除「${row.roleName}」？`, '提示', { type: 'warning' })
  await roleApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>

<style scoped>
.role-tree {
  width: 100%;
  max-height: 320px;
  overflow: auto;
  border: 1px solid var(--app-border);
  border-radius: var(--app-radius-sm);
  padding: 8px;
}
</style>
