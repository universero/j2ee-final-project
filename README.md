# j2ee-final-project

## 本地开发

先安装 Java 21 与 Node.js（版本要求见 frontend/package.json），然后：

```sh
cd frontend
npm install
npm run dev
```

统一命令会先启动 Java 后端（8081）并检查数据库健康，再启动网页（5173）。需要保持终端运行，Ctrl+C 停止本次启动的服务。首次启动联网下载校验过的 Maven 与依赖，缓存到 backend/.tools，不依赖临时目录。

预览地址：http://127.0.0.1:5173/ 。健康检查：http://127.0.0.1:5173/api/health 。开发登录与持久化说明见 [backend/README.md](backend/README.md)。

仅执行 `npm run dev:frontend` 不会启动后端，账号请求可能失败。长期在线需正式部署，不能仅靠本地 Vite 进程。
