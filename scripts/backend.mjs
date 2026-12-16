import { spawn } from 'node:child_process'
import { fileURLToPath } from 'node:url'

const cwd = fileURLToPath(new URL('../backend/', import.meta.url))
const windows = process.platform === 'win32'
const args = process.argv.slice(2)
const goals = args.length ? args : ['-Dmaven.test.skip=true', 'spring-boot:run']
const child = spawn(windows ? 'cmd.exe' : 'sh', windows
  ? ['/d', '/s', '/c', 'mvnw.cmd', ...goals]
  : ['./mvnw', ...goals], { cwd, stdio: 'inherit' })
child.on('error', error => { console.error(error.message); process.exitCode = 1 })
child.on('exit', code => { process.exitCode = code ?? 1 })
