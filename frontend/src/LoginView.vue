<script setup>
import { reactive, ref } from 'vue'
import { ElAlert, ElButton, ElForm, ElFormItem, ElInput } from 'element-plus'
import { ArrowRight, LockKeyhole, UserRound } from 'lucide-vue-next'
import { m, useReducedMotion } from 'motion-v'
import { api, saveSession } from './data'
import WaveArt from './WaveArt.vue'

const emit = defineEmits(['signed-in'])
const form = reactive({ username: '', password: '' })
const busy = ref(false)
const error = ref('')
const reducedMotion = useReducedMotion()
async function signIn() {
  if (busy.value || !form.username.trim() || !form.password) return
  busy.value = true
  error.value = ''
  try {
    const session = await api('auth/login', { username: form.username.trim(), password: form.password })
    saveSession(session)
    emit('signed-in', session)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <m.section
      class="login-card"
      aria-labelledby="login-title"
      :initial="reducedMotion ? false : { opacity: 0, y: 12 }"
      :animate="{ opacity: 1, y: 0 }"
      :transition="{ duration: 0.3 }"
    >
      <div class="login-brand">
        <div class="login-wordmark">
          <img src="/echo.svg" alt="" width="44" height="44" />
          <div><strong>回声台</strong><small>ECHO DESK</small></div>
        </div>
        <WaveArt />
        <p>售后运营<br />工作台</p>
      </div>
      <div class="login-form">
        <img class="compact-brand" src="/echo.svg" alt="回声台" width="44" height="44" />
        <h1 id="login-title">登录回声台</h1>
        <p>使用售后运营账号进入工作台</p>
        <el-form label-position="top" size="large" @submit.prevent="signIn">
          <el-form-item label="账号">
            <el-input v-model="form.username" name="username" autocomplete="username" required>
              <template #prefix><UserRound :size="17" aria-hidden="true" /></template>
            </el-input>
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              name="password"
              type="password"
              autocomplete="current-password"
              show-password
              required
            >
              <template #prefix><LockKeyhole :size="17" aria-hidden="true" /></template>
            </el-input>
          </el-form-item>
          <el-alert v-if="error" :title="error" type="error" :closable="false" />
          <el-button type="primary" native-type="submit" :loading="busy">
            登录工作台 <ArrowRight :size="17" aria-hidden="true" />
          </el-button>
        </el-form>
      </div>
    </m.section>
  </main>
</template>

<style scoped>
.login-page {
  display: grid;
  place-items: center;
  min-height: 100dvh;
  margin: 0;
  padding: clamp(16px, 4vw, 48px);
  background: radial-gradient(ellipse at 18% 0%, #e8efe2 0%, transparent 57%), #f5f6f2;
}
.login-card {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  width: min(100%, 870px);
  overflow: hidden;
  background: white;
  border: 1px solid #dbe4d9;
  border-radius: 22px;
  box-shadow: 0 24px 70px #173e2619;
}
.login-brand {
  position: relative;
  isolation: isolate;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 440px;
  padding: 36px;
  overflow: hidden;
  color: #f0f7e9;
  background: radial-gradient(ellipse at 100% 52%, #2e6048, #143c30 72%);
}
.login-brand .wave-art {
  z-index: -1;
  inset: auto -16% 2% auto;
  width: 126%;
  height: 74%;
  opacity: .8;
  mask-image: linear-gradient(160deg, transparent 4%, black 57%);
}
.login-wordmark { display: flex; align-items: center; gap: 12px; }
.login-wordmark strong,
.login-wordmark small { display: block; }
.login-wordmark strong { font-size: 19px; letter-spacing: 1.8px; }
.login-wordmark small { color: #acccb9; font-size: 9px; font-weight: 750; letter-spacing: 2.4px; }
.login-brand p { margin: 0; font-size: clamp(32px, 4.5vw, 48px); line-height: 1.18; font-weight: 700; }
.login-form { align-self: center; min-width: 0; padding: clamp(28px, 5vw, 56px); }
.login-form h1 { margin: 0 0 4px; font-size: 30px; letter-spacing: -.5px; }
.login-form p { color: #657165; margin: 0 0 26px; }
.login-form :deep(.el-input__wrapper) { --el-input-focus-border-color: #347d61; border-radius: 8px; }
.login-form :deep(.el-input__prefix-inner) { color: #56806c; }
.login-form .el-button {
  width: 100%;
  margin-top: 14px;
  border-radius: 8px;
  font-weight: 650;
  --el-color-primary: #216447;
  --el-button-hover-bg-color: #2b7656;
  --el-button-hover-border-color: #2b7656;
}
.login-form .el-button svg { margin-left: 6px; }
.compact-brand { display: none; }
@media (max-width: 670px) {
  .login-card { display: block; width: min(100%, 425px); border-radius: 17px; }
  .login-brand { display: none; }
  .compact-brand { display: block; margin-bottom: 15px; }
  .login-form h1 { font-size: 26px; }
}
</style>
