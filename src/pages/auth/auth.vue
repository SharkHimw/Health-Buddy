<script setup>
import { computed, inject, nextTick, reactive, ref, watch } from 'vue'
import WelcomeArt from './components/WelcomeArt.vue'
import GuideProgress from './components/GuideProgress.vue'
import PetAdoption from './components/PetAdoption.vue'
import { useSystemBack } from '../../components/shared/useSystemBack.js'
import { authKey } from '../../data/auth.js'
import { androidDebug } from '../../api/endpoint.js'
import { normalizeAccount, validRegistrationAccount } from '../../data/pets.js'

const auth = inject(authKey)
function seenIntroduction() {
  try { return localStorage.getItem('health-buddy.introduction-seen') === 'yes' } catch { return false }
}
const returning = seenIntroduction()
const step = ref(auth.user.value ? 3 : returning ? 2 : 0)
const mode = ref(returning ? 'login' : 'register')
const registering = computed(() => mode.value === 'register')
const fields = reactive({ username: '', nickname: '', password: '' })
const busy = ref(false)
const developmentEntry = import.meta.env.DEV || androidDebug
const developmentBusy = ref(false)
const error = ref('')
const errorBox = ref(null)
const heading = ref(null)
const visiblePassword = ref(false)

function previousStep() {
  if (busy.value) return true
  if (step.value !== 1 && step.value !== 2) return false
  step.value--
  return true
}
useSystemBack(previousStep)

function rememberIntroduction() {
  try { localStorage.setItem('health-buddy.introduction-seen', 'yes') } catch { /* 引导仍可继续。 */ }
}
watch(() => auth.user.value, user => {
  if (user && !user.pet) step.value = 3
  else if (!user && step.value === 3) { step.value = 2; mode.value = 'login' }
})
watch(step, async value => {
  error.value = ''
  if (value >= 2) {
    rememberIntroduction()
  }
  await nextTick()
  heading.value?.focus({ preventScroll: true })
  window.scrollTo({ top: 0, behavior: 'instant' })
})

function showAccount(nextMode = 'register') {
  mode.value = nextMode
  step.value = 2
  error.value = ''
  fields.password = ''
  visiblePassword.value = false
}

async function reportError(failure) {
  error.value = failure.message
  await nextTick()
  errorBox.value?.focus()
}

async function submit() {
  if (busy.value) return
  error.value = ''
  try {
    const username = normalizeAccount(fields.username)
    if (registering.value && !validRegistrationAccount(username)) throw new Error('请填写有效的邮箱或中国大陆手机号')
    if (!registering.value && !username) throw new Error('请填写你的邮箱、手机号或原有账号')
    if (fields.password.length < 8 || fields.password.length > 64 || new TextEncoder().encode(fields.password).length > 72 || !fields.password.trim()) {
      throw new Error('密码需为 8–64 个字符，中文密码最多 72 字节')
    }
    if (registering.value && !fields.nickname.trim()) throw new Error('请填写你的昵称')
    busy.value = true
    const payload = { username, password: fields.password }
    if (registering.value) payload.nickname = fields.nickname.trim()
    await auth[mode.value](payload)
    fields.password = ''
  } catch (failure) { await reportError(failure) }
  finally { busy.value = false }
}

async function adopt(pet) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try { await auth.adoptPet(pet) }
  catch (failure) { await reportError(failure) }
  finally { busy.value = false }
}

async function changeAccount() {
  if (busy.value) return
  busy.value = true
  try { await auth.logout() } catch (failure) { await reportError(failure) }
  finally { busy.value = false }
}

async function developmentLogin() {
  if (busy.value || !developmentEntry) return
  busy.value = true
  developmentBusy.value = true
  error.value = ''
  try {
    await auth.developmentLogin()
    rememberIntroduction()
  } catch (failure) { await reportError(failure) }
  finally { busy.value = false; developmentBusy.value = false }
}
</script>

<template>
  <main class="onboarding" :class="`guide-step-${step}`" lang="zh-CN">
    <header class="guide-header">
      <button v-if="step > 0 && step < 3" type="button" class="guide-back" :disabled="busy" aria-label="返回上一步" @click="previousStep"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="m14 5-7 7 7 7" /></svg></button>
      <span v-else class="brand-leaf" aria-hidden="true"><svg viewBox="0 0 30 30"><path d="M24 5C11 4 4 11 8 19c8 7 17-1 16-14Z" /><path d="M6 26c0-9 7-12 13-17" /></svg></span>
      <span class="guide-brand">Heath-Buddy</span>
      <button v-if="step < 2" class="guide-skip" type="button" :disabled="busy" @click="showAccount()">跳过介绍</button>
      <button v-else-if="step === 3" class="guide-skip" type="button" :disabled="busy" @click="changeAccount">换个账号</button>
      <span v-else class="header-end" aria-hidden="true"></span>
    </header>

    <aside v-if="developmentEntry && step < 3" class="development-entry">
      <button type="button" :disabled="busy" :aria-busy="developmentBusy" @click="developmentLogin"><span>{{ developmentBusy ? '正在进入…' : '临时一键登录' }}</span><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h15m-6-6 6 6-6 6" /></svg></button>
      <p>开发体验账号 · 直接进入首页</p>
    </aside>
    <p v-if="error && step < 2" ref="errorBox" class="guide-error" role="alert" tabindex="-1">{{ error }}</p>

    <section v-if="step < 2" :key="step" class="introduction">
      <div class="art-space"><WelcomeArt :kind="step === 0 ? 'walk' : 'care'" /></div>
      <div class="guide-copy"><h1 ref="heading" tabindex="-1">{{ step === 0 ? '把散步，' : '好好吃饭，' }}<br />{{ step === 0 ? '变成一起出发。' : '也好好陪伴。' }}</h1><p>{{ step === 0 ? '记下每一次跑步与步行。' : '记下一餐，安排一点小目标。' }}<br />{{ step === 0 ? '步子不必很大，伙伴会陪你慢慢来。' : '照顾自己，也陪伴它慢慢长大。' }}</p></div>
      <footer class="guide-footer"><GuideProgress :step="step" /><button class="guide-primary" type="button" :disabled="busy" @click="step === 0 ? step++ : showAccount()">{{ step === 0 ? '下一步' : '认识我的伙伴' }}</button><p class="login-shortcut">已经有账号？<button type="button" :disabled="busy" @click="showAccount('login')">直接登录</button></p></footer>
    </section>

    <section v-else-if="step === 2" class="account-page">
      <div class="guide-copy account-copy"><h1 ref="heading" tabindex="-1">{{ registering ? '留个名字，' : '欢迎回来，' }}<br />{{ registering ? '我们就认识了。' : '伙伴在等你。' }}</h1><p>{{ registering ? '先认识你，再一起挑选一位小伙伴。' : '登录账号，继续你们的小日常。' }}</p></div>
      <p v-if="auth.message.value && !error" class="session-message" role="status">{{ auth.message.value }}</p>
      <form id="buddy-account" :key="mode" :aria-busy="busy" @submit.prevent="submit">
        <fieldset :disabled="busy">
          <label for="auth-account">{{ registering ? '邮箱或手机号' : '登录账号' }}</label>
          <input id="auth-account" v-model.trim="fields.username" name="username" autocomplete="username" autocapitalize="none" :spellcheck="false" :inputmode="/^[+0-9]/.test(fields.username) ? 'tel' : 'email'" :placeholder="registering ? '邮箱地址 / 手机号' : '邮箱、手机号或原有账号'" maxlength="254" required />
          <template v-if="registering"><label for="auth-nickname">你的昵称</label><input id="auth-nickname" v-model.trim="fields.nickname" name="nickname" autocomplete="nickname" placeholder="希望伙伴怎么称呼你？" maxlength="40" required /></template>
          <label for="auth-password">密码</label>
          <div class="password-field"><input id="auth-password" v-model="fields.password" name="password" :type="visiblePassword ? 'text' : 'password'" :autocomplete="registering ? 'new-password' : 'current-password'" placeholder="8–64 位，给账号一份安心" minlength="8" maxlength="64" required /><button type="button" :aria-pressed="visiblePassword" :aria-label="visiblePassword ? '隐藏密码' : '显示密码'" @click="visiblePassword = !visiblePassword"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M2 12s4-6 10-6 10 6 10 6-4 6-10 6S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/><path v-if="visiblePassword" d="m4 21 16-18"/></svg></button></div>
        </fieldset>
        <p v-if="error" ref="errorBox" class="guide-error" role="alert" tabindex="-1">{{ error }}</p>
      </form>
      <footer class="guide-footer account-footer"><GuideProgress :step="2" /><button form="buddy-account" class="guide-primary" type="submit" :disabled="busy">{{ busy ? (registering ? '正在认识你…' : '正在登录…') : (registering ? '注册，去见伙伴' : '登录') }}</button><p class="login-shortcut">{{ registering ? '已经有账号？' : '还没有账号？' }}<button type="button" :disabled="busy" @click="showAccount(registering ? 'login' : 'register')">{{ registering ? '去登录' : '去注册' }}</button></p></footer>
    </section>

    <PetAdoption v-else :busy="busy" :error="error" @adopt="adopt" />
  </main>
</template>

<style src="./onboarding.css"></style>
<style scoped>
.guide-step-0 { background: #f1f4eb; }.guide-step-1 { background: #f0f4f0; }
.guide-header {
  position: sticky;
  top: env(safe-area-inset-top);
  z-index: 3;
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 35px;
  margin-inline: -30px;
  padding: 4px 30px;
  background: #f7f7f3;
}
.guide-header::before {
  position: absolute;
  inset: auto 0 100%;
  height: env(safe-area-inset-top);
  background: inherit;
  content: '';
}
.guide-brand { color: #526348; font-size: 15px; font-weight: 700; letter-spacing: -.3px; }
.brand-leaf, .guide-back { display: grid; place-items: center; width: 26px; height: 32px; flex: none; }
.brand-leaf svg { width: 26px; height: 26px; fill: #d5e2c7; stroke: #69834f; stroke-width: 1.7; stroke-linecap: round; stroke-linejoin: round; }
.brand-leaf svg path:last-child { fill: none; }
.guide-back { margin: 0; padding: 0; border: 0; border-radius: 7px; background: transparent; }
.guide-back svg { width: 22px; height: 22px; fill: none; stroke: #627459; stroke-width: 1.7; stroke-linecap: round; stroke-linejoin: round; }
.guide-skip, .header-end { margin-left: auto; }
.guide-skip { min-height: 36px; padding: 6px 0 6px 10px; border: 0; border-radius: 6px; color: #85917a; background: transparent; font-size: 11px; }
.development-entry { margin-top: 18px; }
.development-entry button { display: flex; align-items: center; justify-content: space-between; width: 100%; min-height: 44px; padding: 10px 14px; border: 1px solid #cbd8be; border-radius: 12px; color: #4d7436; background: #e9f0e1; font-size: 13px; font-weight: 600; }
.development-entry svg { width: 18px; height: 18px; fill: none; stroke: currentColor; stroke-width: 1.6; stroke-linecap: round; stroke-linejoin: round; }
.development-entry p { margin: 5px 0 0; color: #7c8971; font-size: 10px; text-align: center; }
.introduction, .account-page { display: flex; flex: 1; flex-direction: column; }
.art-space { display: flex; flex: 1; align-items: center; min-height: 255px; max-height: 430px; margin: 14px -12px 12px; }
.guide-copy h1:focus { outline: none; }
.guide-copy { padding-top: 8px; }
.guide-footer { padding-top: 34px; margin-top: auto; }
.login-shortcut { display: flex; justify-content: center; align-items: center; gap: 4px; margin: 19px 0 0; color: #8b9483; font-size: 12px; }
.login-shortcut button { min-height: 28px; padding: 2px 4px; border: 0; border-radius: 5px; color: #4d7436; background: transparent; font-size: 12px; }
.account-copy { margin-top: clamp(35px,7dvh,65px); }
.account-page form { margin-top: 30px; }
fieldset { display: grid; gap: 8px; min-width: 0; padding: 0; margin: 0; border: 0; }
fieldset > label { margin-top: 18px; color: #53634a; font-size: 12px; font-weight: 600; }
fieldset > label:first-child { margin-top: 0; }
fieldset input { width: 100%; height: 50px; min-width: 0; padding: 12px 14px; border: 1px solid #dce3d6; border-radius: 12px; color: #34422c; background: #fffefa; font-size: 15px; }
fieldset input::placeholder { color: #a2aa9a; font-size: 13px; }
.password-field { position: relative; }.password-field input { padding-right: 52px; }
.password-field button { position: absolute; right: 5px; top: 5px; display: grid; place-items: center; width: 40px; height: 40px; padding: 10px; border: 0; border-radius: 8px; background: transparent; }
.password-field svg { width: 20px; height: 20px; fill: none; stroke: #8c9a7e; stroke-width: 1.5; stroke-linecap: round; }
.session-message { margin: 20px 0 -8px; padding: 10px 12px; border-radius: 9px; color: #667653; background: #e8efdf; font-size: 12px; }
.account-footer { padding-top: 40px; }
@media (max-height: 740px) { .art-space { min-height: 230px; margin-top: 4px; } .guide-footer { padding-top: 24px; } .account-copy { margin-top: 26px; } .account-page form { margin-top: 22px; } }
</style>
