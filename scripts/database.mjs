// Local MySQL 8 only. No password in the command line or the backup.
import { spawnSync } from 'node:child_process'
import { createReadStream, closeSync, mkdirSync, openSync, renameSync } from 'node:fs'
import { createHash } from 'node:crypto'
import { homedir } from 'node:os'
import { join, resolve } from 'node:path'
import { createInterface } from 'node:readline/promises'
import { Writable } from 'node:stream'

const [action, file] = process.argv.slice(2)
const database = process.env.HB_DATABASE || 'health_buddy'
const user = process.env.DB_USERNAME || 'root'
const port = process.env.HB_MYSQL_PORT || '3306'
const options = ['--no-defaults', '--protocol=TCP', '--host=127.0.0.1',
  '--port=' + port, '--user=' + user, '--default-character-set=utf8mb4']

async function ask(prompt, hidden = false) {
  if (!process.stdin.isTTY) throw Error('请在终端运行，或提供 DB_PASSWORD 和备份文件路径。')
  process.stdout.write(prompt)
  const output = hidden ? new Writable({ write(_data, _encoding, done) { done() } }) : process.stdout
  const rl = createInterface({ input: process.stdin, output, terminal: true })
  try { return await rl.question('') }
  finally { rl.close(); if (hidden) console.log() }
}

async function digest(path) {
  const hash = createHash('sha256')
  for await (const chunk of createReadStream(path)) hash.update(chunk)
  return hash.digest('hex').slice(0, 16)
}

async function main() {
  if (!['init','backup','restore'].includes(action)) throw Error('请选择 init、backup 或 restore。')
  if (!/^[a-zA-Z][a-zA-Z0-9_]{0,63}$/.test(database) ||
      /^(mysql|sys|information_schema|performance_schema)$/i.test(database) ||
      !/^\d{1,5}$/.test(port) || Number(port) < 1 || Number(port) > 65535)
    throw Error('请检查 HB_DATABASE 和 HB_MYSQL_PORT。')
  console.log('本机 MySQL  ' + user + '@127.0.0.1:' + port + '/' + database)
  if (process.env.DB_URL && !process.env.HB_DATABASE)
    throw Error('已设置 DB_URL。工具只访问本机，请明确设置 HB_DATABASE 和对应的 HB_MYSQL_PORT。')
  let path
  if (action === 'restore') {
    path = resolve((file || await ask('请拖入本工具生成的可信 .sql 文件并回车：')).trim().replace(/^"|"$/g, ''))
    const expected = path.match(/-([0-9a-f]{16})\.sql$/)?.[1]
    if (!expected || expected !== await digest(path)) throw Error('备份校验失败。请保留原文件名，重新复制完整备份。')
  }
  const password = process.env.DB_PASSWORD ?? await ask('MySQL 密码（输入时隐藏）：', true)
  function run(tool, args, stdin = 'ignore', stdout = 'pipe') {
    const result = spawnSync(tool, [...options, ...args], {
      stdio: [stdin, stdout, 'inherit'], encoding: 'utf8',
      env: { ...process.env, MYSQL_PWD: password }
    })
    if (result.error) throw result.error
    if (result.status !== 0) throw Error(tool + ' 执行失败，请检查上方错误。')
    return result.stdout?.trim()
  }
  const query = sql => run('mysql', ['--batch', '--skip-column-names', '--execute', sql])
  if (action === 'backup') {
    const dir = join(homedir(), 'Heath-Buddy-backups')
    mkdirSync(dir, { recursive: true })
    const base = join(dir, database + '-' + new Date().toISOString().replace(/[:.]/g, '-'))
    const temp = base + '.partial'
    const fd = openSync(temp, 'wx', 0o600)
    try {
      run('mysqldump', ['--single-transaction', '--quick', '--hex-blob',
        '--set-gtid-purged=OFF', '--no-tablespaces', '--skip-add-drop-table',
        '--skip-add-locks', '--skip-triggers', '--column-statistics=0', database], 'ignore', fd)
    } finally { closeSync(fd) }
    path = base + '-' + await digest(temp) + '.sql'
    renameSync(temp, path)
    console.log('已备份到 ' + path)
    return
  }

  // Restore only to a missing or empty schema. Dumps contain no DROP TABLE or USE.
  const exists = query("SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='" + database + "'")
  if (exists === '0') query('CREATE DATABASE `' + database + '` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci')
  const count = query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='" + database + "'")
  if (action === 'init') {
    console.log(count === '0' ? '空库已就绪。启动后端即可自动建表。' : '目标库已有表，未做更改。旧版数据库请先核对迁移历史。')
    return
  }
  if (count !== '0') throw Error('目标库已有表，已停止恢复。请改用新的空库，原库保持不变。')
  const fd = openSync(path, 'r')
  try { run('mysql', ['--binary-mode', '--database=' + database], fd, 'inherit') }
  finally { closeSync(fd) }
  console.log('已恢复至 ' + database + '。请启动后端检查迁移版本。')
}
main().catch(error => { console.error(error.message); process.exitCode = 1 })
