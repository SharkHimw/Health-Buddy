import { execFileSync, spawn } from 'node:child_process'
import { existsSync } from 'node:fs'
import { join, resolve } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { findWirelessDevice } from './android-wifi.mjs'
import config from '../capacitor.config.json' with { type: 'json' }

const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT || join(process.env.LOCALAPPDATA, 'Android', 'Sdk')
const adb = join(sdk, 'platform-tools', 'adb.exe')
const apk = resolve('android/app/build/outputs/apk/debug/app-debug.apk')
const avdHome = resolve('work/android-avd.local')
const avdName = 'HealthBuddy_API_37'
const localAvd = existsSync(join(avdHome, avdName + '.ini'))
const wifi = process.argv.includes('--wifi')
const phone = wifi || process.argv.includes('--phone')
const connectOnly = process.argv.includes('--connect-only') || (wifi && !process.argv.includes('--install'))
const run = (...args) => execFileSync(adb, args, { encoding: 'utf8', timeout: 120000 }).trim()

function findEmulator() {
  const devices = [...run('devices').matchAll(/^(emulator-\d+)\s+device\b/gm)].map(m => m[1])
  if (localAvd) return devices.find(id => run('-s', id, 'emu', 'avd', 'name').split(/\s+/)[0] === avdName)
  if (devices.length > 1) throw new Error('请只保留一个要调试的模拟器。')
  return devices[0]
}

async function startEmulator() {
  let device = findEmulator()
  if (!device) {
    if (!localAvd) throw new Error('请先在 Android Studio 的 Device Manager 启动模拟器。')
    console.log('正在启动 ' + avdName)
    const emulator = spawn(join(sdk, 'emulator', 'emulator.exe'), ['-avd', avdName, '-no-boot-anim', '-no-snapshot'], {
      detached: true, stdio: 'ignore', env: { ...process.env, ANDROID_AVD_HOME: avdHome },
    })
    emulator.unref()
  }
  const deadline = Date.now() + 240000
  while (!device || run('-s', device, 'shell', 'getprop', 'sys.boot_completed') !== '1') {
    if (Date.now() > deadline) throw new Error('模拟器启动超时，请检查模拟器窗口。')
    await delay(2000)
    device = findEmulator()
  }
  return device
}

async function start() {
  if (!existsSync(adb)) throw new Error('找不到 adb.exe，请设置 ANDROID_HOME。')
  if (!connectOnly && !existsSync(apk)) throw new Error('请先运行 npm run android:debug。')
  // Pin the selected transport so that disconnecting never targets another device.
  let device
  if (wifi) device = findWirelessDevice(run('devices'))
  else if (phone) device = run('-d', 'get-serialno')
  else device = await startEmulator()
  const target = (...args) => run('-s', device, ...args)
  if (wifi && target('shell', 'getprop', 'ro.kernel.qemu') === '1') {
    throw new Error('无线目标是模拟器，请连接真机。')
  }
  console.log('调试设备', phone ? target('shell', 'getprop', 'ro.product.model') : device)
  if (wifi && connectOnly && !target('shell', 'pm', 'path', config.appId).startsWith('package:')) {
    throw new Error('手机尚未安装健康伙伴，请先运行 npm run android:wifi -- --install。')
  }
  const binding = target('reverse', '--list').split(/\r?\n/).find(line => line.split(/\s+/)[1] === 'tcp:8081')
  if (binding && !binding.endsWith(' tcp:8081')) throw new Error('设备 8081 端口已转发至其他服务。')
  if (!connectOnly) {
    console.log('正在安装，请留意手机上的安装确认提示。')
    console.log(target('install', '-r', apk))
  }
  if (!binding) target('reverse', '--no-rebind', 'tcp:8081', 'tcp:8081')
  console.log(target('shell', 'am', 'start', '-W', '-n', config.appId + '/.MainActivity'))
}

start().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
