<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="消息分类">
          <el-select v-model="filter.category" placeholder="全部分类" clearable>
            <el-option
              v-for="(item, key) in NOTIFY_CATEGORY"
              :key="key"
              :label="item.label"
              :value="key"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="阅读状态">
          <el-select v-model="filter.status" placeholder="全部" clearable>
            <el-option label="未读" value="UNREAD" />
            <el-option label="已读" value="READ" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="标题/内容/单据号"
            clearable
            style="width: 220px"
            @keyup.enter="load"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
        <el-form-item style="margin-left: auto">
          <el-button
            type="primary"
            plain
            :icon="Select"
            :disabled="unreadTotal === 0"
            @click="markAllRead"
          >
            全部标为已读（{{ unreadTotal }}）
          </el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" border>
        <el-table-column label="状态" width="76">
          <template #default="{ row }">
            <span class="read-dot" :class="{ 'is-unread': !row.read }"></span>
            <span :class="row.read ? 'state-read' : 'state-unread'">
              {{ row.read ? '已读' : '未读' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="104">
          <template #default="{ row }">
            <el-tag :type="NOTIFY_CATEGORY[row.category]?.tag" effect="light">
              {{ NOTIFY_CATEGORY[row.category]?.label || row.category }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="优先级" width="88">
          <template #default="{ row }">
            <el-tag :type="NOTIFY_LEVEL[row.level]?.tag" effect="plain">
              {{ NOTIFY_LEVEL[row.level]?.label || '普通' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="标题" width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'title-unread': !row.read }">{{ row.title }}</span>
          </template>
        </el-table-column>
        <el-table-column label="内容" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">{{ row.content }}</template>
        </el-table-column>
        <el-table-column label="关联单据" width="170">
          <template #default="{ row }">{{ row.bizNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="时间" width="164">
          <template #default="{ row }">{{ row.createTime }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.route" link type="primary" @click="handle(row)">去处理</el-button>
            <el-button v-if="!row.read" link type="primary" @click="markRead(row)"
              >标记已读</el-button
            >
            <span v-if="row.read && !row.route" class="state-read">-</span>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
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
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh, Search, Select } from '@element-plus/icons-vue'
import { notificationApi } from '@/api'
import { NOTIFY_CATEGORY, NOTIFY_LEVEL } from '@/constants/dict'

const router = useRouter()

/** 查询条件：status 空表示不限阅读状态 */
const filter = reactive({ page: 1, pageSize: 20, category: '', status: '', keyword: '' })
const page = ref(null)
const loading = ref(false)
const unreadTotal = ref(0)

/** 加载消息列表与未读数 */
async function load() {
  loading.value = true
  try {
    page.value = await notificationApi.page(filter)
    const { total } = await notificationApi.unreadCount()
    unreadTotal.value = total
  } finally {
    loading.value = false
  }
}

/** 重置查询条件后重新加载 */
function reset() {
  Object.assign(filter, { page: 1, category: '', status: '', keyword: '' })
  load()
}

/** 标记单条已读 */
async function markRead(row) {
  await notificationApi.read(row.id)
  await load()
}

/** 按当前分类全部标为已读 */
async function markAllRead() {
  await notificationApi.readAll(filter.category)
  ElMessage.success('已全部标为已读')
  await load()
}

/**
 * 去处理：先标记已读，再跳转到消息关联的业务页面
 * @param {object} row 当前消息
 */
async function handle(row) {
  await notificationApi.read(row.id)
  router.push(row.route)
}

onMounted(load)
</script>

<style scoped>
/* 未读红点 */
.read-dot {
  display: inline-block;
  width: 7px;
  height: 7px;
  margin-right: 6px;
  border-radius: 50%;
  background: transparent;
}
.read-dot.is-unread {
  background: var(--app-red);
}
.state-unread {
  color: var(--app-text);
  font-weight: 500;
}
.state-read {
  color: var(--app-text-3);
}
/* 未读标题加粗，扫一眼就能区分 */
.title-unread {
  font-weight: 600;
  color: var(--app-text);
}
</style>
