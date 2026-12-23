<template>
  <div class="login-wrap">
    <div class="login-glow" aria-hidden="true"></div>

    <div class="login-box">
      <div class="login-head">
        <div class="login-mark">金</div>
        <h1 class="login-title">金序 MES</h1>
        <p class="login-sub">五金钣金加工行业版 · V1.0</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent>
        <el-form-item prop="tenantCode">
          <el-input v-model="form.tenantCode" placeholder="租户编码（演示：metal_demo）" />
        </el-form-item>
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名（demo / admin）" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" show-password />
        </el-form-item>
        <el-button class="login-submit" type="primary" size="large" :loading="loading" @click="login">
          登 录
        </el-button>
      </el-form>

      <div class="login-tip">演示租户：metal_demo ／ demo ／ 123456</div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const formRef = ref()
const loading = ref(false)
const store = useUserStore()

const form = ref({
  tenantCode: 'metal_demo',
  username: 'admin',
  password: '123456'
})

const rules = {
  tenantCode: [{ required: true, message: '租户编码必填' }],
  username: [{ required: true, message: '用户名必填' }],
  password: [{ required: true, message: '密码必填' }]
}

async function login() {
  await formRef.value.validate()
  loading.value = true
  try {
    const data = await authApi.login(form.value)
    store.login(data)
    ElMessage.success('登录成功')
    const redirect = route.query.redirect || '/'
    router.push(redirect)
  } catch {
    // request.js 已统一弹出错误提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  position: relative;
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f5f7;
  overflow: hidden;
}

/* 柔和的品牌光晕背景（Apple 风格） */
.login-glow {
  position: absolute;
  inset: -20%;
  background:
    radial-gradient(38% 38% at 22% 26%, rgba(0, 113, 227, 0.22) 0%, rgba(0, 113, 227, 0) 70%),
    radial-gradient(34% 34% at 80% 24%, rgba(52, 199, 89, 0.16) 0%, rgba(52, 199, 89, 0) 70%),
    radial-gradient(42% 42% at 68% 82%, rgba(255, 149, 0, 0.16) 0%, rgba(255, 149, 0, 0) 72%);
  filter: blur(10px);
  pointer-events: none;
}

.login-box {
  position: relative;
  width: 400px;
  padding: 40px 38px 30px;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: saturate(180%) blur(30px);
  -webkit-backdrop-filter: saturate(180%) blur(30px);
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 24px;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.14);
}

.login-head {
  text-align: center;
  margin-bottom: 30px;
}
.login-mark {
  width: 56px;
  height: 56px;
  margin: 0 auto 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 16px;
  background: linear-gradient(135deg, #0071e3 0%, #0058b0 100%);
  color: #fff;
  font-size: 26px;
  font-weight: 700;
  box-shadow: 0 10px 24px rgba(0, 113, 227, 0.36);
}
.login-title {
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--app-text);
}
.login-sub {
  margin-top: 6px;
  font-size: 13px;
  color: var(--app-text-2);
}

.login-submit {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  font-size: 15px;
  font-weight: 500;
  border-radius: 12px;
}

.login-tip {
  margin-top: 22px;
  text-align: center;
  font-size: 12px;
  color: var(--app-text-3);
}

:deep(.el-form-item) {
  margin-bottom: 18px;
}
:deep(.el-input__wrapper) {
  padding: 1px 14px;
  border-radius: 12px;
}
</style>
