import { spawn } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import path from 'node:path'
import net from 'node:net'
const frontendDir = fileURLToPath(new URL('..', import.meta.url))
const backendDir = path.resolve(frontendDir, '../backend')
const showcase = process.argv[2] === '--showcase'
if (showcase) {
  process.argv.splice(2, 1)
  Object.assign(process.env, {
    VITE_SHOWCASE: 'true', VITE_API_BASE_URL: '/api',
    VITE_ACCOUNT_BACKEND: 'true', VITE_ACTIVITY_DEMO: 'false',
    VITE_LANDING_ACTIVITIES_URL: '', VITE_LANDING_EVENTS_URL: '',
    JAVA_TOOL_OPTIONS: (process.env.JAVA_TOOL_OPTIONS || '') + ' -Duser.timezone=Asia/Shanghai',
  })
}
const port = 8081
let backend, frontend, stopping = false
function launch(command, args, cwd) {
  return spawn(command, args, { cwd, stdio: 'inherit', detached: true, env: { ...process.env, PORT: String(port) } })
}
function stop(code = 0) {
  if (stopping) return
  stopping = true
  for (const child of [frontend, backend]) {
    if (child?.pid) { try { process.kill(-child.pid, 'SIGTERM') } catch {} }
  }
  process.exitCode = code
}
process.on('SIGINT', () => stop())
process.on('SIGTERM', () => stop())
async function healthy() {
  try {
    const response = await fetch(`http://127.0.0.1:${port}/api/health`, {signal: AbortSignal.timeout(2000)})
    const body = await response.json()
<<<<<<< Updated upstream
    // 后端接口统一为 {code, data} 结构；兼容早期的扁平响应。
    const health = body?.data ?? body
=======
>>>>>>> Stashed changes
    if (showcase) {
      const ready = await fetch('http://127.0.0.1:8081/api/activities?pageSize=1')
      if (!ready.ok || (await ready.json()).data.total < 150) return false
    }
<<<<<<< Updated upstream
    return response.ok && health?.service === "actiful-backend" && health?.status === "UP"
=======
    return response.ok && body.service === 'actiful-backend' && body.status === 'UP'
>>>>>>> Stashed changes
  } catch { return false }
}
async function occupied() {
  return new Promise(resolve => {
    const socket = net.connect(port, '127.0.0.1')
    socket.setTimeout(1000)
    socket.once('connect', () => {socket.destroy();resolve(true)})
    socket.once('error', () => {socket.destroy();resolve(false)})
    socket.once('timeout', () => {socket.destroy();resolve(false)})
  })
}
try {
  if (showcase && await occupied()) throw new Error('请先停止占用 8081 的后端，再启动独立演示库。')
  if (!await healthy()) {
    if (await occupied()) throw new Error('8081 已被其他服务占用或后端不健康，请先检查该端口。')
    console.log('正在启动后端；首次下载依赖可能需要几分钟，请保持终端运行。')
    backend = launch('./mvnw', ['spring-boot:run', showcase ? '-Dspring-boot.run.profiles=dev,showcase' : '-Dspring-boot.run.profiles=dev'], backendDir)
    backend.on('error', error => {console.error('后端无法启动：', error.message);stop(1)})
    backend.on('exit', code => {if (!stopping) {console.error(`后端已停止（${code}），同时关闭前端，请处理上方错误后重新运行 npm run dev。`);stop(1)}})
    const deadline = Date.now() + 600000
    while (!stopping && !await healthy()) {
      if (Date.now() > deadline) throw new Error('后端启动超时，请检查下载网络及上方日志。')
      await new Promise(resolve => setTimeout(resolve, 1000))
    }
  }
  if (!stopping) {
    console.log('后端健康检查通过，启动前端（访问地址见下方 Vite 输出）。')
    frontend = launch(process.execPath, ['node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', '5173', '--strictPort', ...process.argv.slice(2)], frontendDir)
    frontend.on('error', error => {console.error(error.message);stop(1)})
    frontend.on('exit', code => {if (!stopping) stop(code || 0)})
  }
} catch (error) {console.error(error.message);stop(1)}
