import { execFileSync } from 'node:child_process'
import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import base from '../capacitor.config.json' with { type: 'json' }

const cli = process.platform === 'win32'
  ? join(process.env.ProgramFiles, 'Tailscale', 'tailscale.exe') : 'tailscale'
const host = (process.env.HB_TAILSCALE_HOST ||
  JSON.parse(execFileSync(cli, ['status', '--json'], { encoding: 'utf8' })).Self.DNSName
).trim().toLowerCase().replace(/\.$/, '')
if (!/^[a-z0-9-]+(?:\.[a-z0-9-]+)+\.ts\.net$/.test(host)) {
  throw new Error('请检查 Tailscale 连接或指定 HB_TAILSCALE_HOST（仅主机名）。')
}

// No server.url: the HTML, scripts and images still load from the APK.
const config = {
  ...base,
  appId: base.appId + '.tailscale',
  server: { androidScheme: 'https', hostname: host + ':4173' },
}
const assets = new URL('../android/app/src/tailscale/assets/', import.meta.url)
mkdirSync(assets, { recursive: true })
writeFileSync(new URL('capacitor.config.json', assets), JSON.stringify(config, null, 2) + '\n')
console.log('请确保后端本地配置包含 app.android-origin=https://' + config.server.hostname)
