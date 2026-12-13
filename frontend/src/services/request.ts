/** URL 查询参数可接收的值。null 和 undefined 表示省略该参数。 */
type QueryValue = string | number | boolean | null | undefined

/**
 * 继承浏览器 fetch 的选项，例如 method、headers 和用于取消请求的 signal。
 * Omit 去掉原生 body 字段。调用方用 json 传入对象，由本文件统一序列化。
 */
interface RequestOptions extends Omit<RequestInit, 'body'> {
  /** 放在 URL 问号后的参数，例如 { limit: 6 } 会生成 ?limit=6。 */
  query?: Record<string, QueryValue>
  /** 请求正文。传普通对象即可，null 也可以作为合法的 JSON 正文发送。 */
  json?: unknown
  /** 允许直接返回 JSON 值，例如旧接口直接返回数组。默认要求标准响应结构。 */
  allowBareResponse?: boolean
  /** 使用活动详情和个人活动接口约定的 Session Cookie。 */
  session?: boolean
}

/** OpenAPI 中错误响应的内容。部分字段可能缺失，例如代理只返回了 HTTP 状态码。 */
interface ApiErrorBody {
  /** 业务错误码，可用于区分参数错误、活动已满等情况。 */
  code?: string
  /** 后端给出的错误说明。 */
  message?: string
  /** 按表单字段提供的校验提示，键为字段名，值为错误文案。 */
  fieldErrors?: Record<string, string> | null
  /** 后端请求追踪编号，可用来定位服务日志。 */
  traceId?: string | null
}

/** 请求已收到响应，但 HTTP 状态、业务结果或响应格式有问题时抛出的错误。 */
export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly details: ApiErrorBody = {},
  ) {
    super(details.message || `请求失败（HTTP ${status}）`)
    this.name = 'ApiError'
  }
}

/**
 * Vite 从环境配置中读取后端地址，例如 https://api.example.com 或 /api。
 * 未配置时为空字符串，根相对路径（如 /activities/hot）会请求当前网站。
 */
export const apiBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim() ?? ''

/**
 * 按 OpenAPI 契约发送 JSON 请求。标准成功响应为 { code: 'OK', message, data }，
 * 调用方 await 后直接拿到 data。T 表示 data 的预期 TypeScript 类型，
 * 它只用于编译期提示。需要检查具体字段时，由各业务 service 校验。
 *
 * @example
 * const activities = await request<SimpleActivity[]>('/activities/hot', {
 *   query: { campus: '闵行校区', limit: 6 },
 *   headers: { Authorization: `Bearer ${accessToken}` },
 * })
 *
 * @example
 * await request('/auth/email-code', {
 *   method: 'POST',
 *   json: { email: 'student@example.com' },
 * })
 *
 * fetch 本身遇到断网或请求取消时会抛出浏览器原始错误，调用方也可用 try/catch 处理。
 */
export async function request<T = unknown>(
  path: string,
  { query, json, allowBareResponse = false, session = false, ...options }: RequestOptions = {},
): Promise<T> {
  // 完整的 HTTP(S) 地址可直接发请求。相对路径拼到后端地址后面，保留 /api 等路径前缀。
  const base = apiBaseUrl || (session ? '/api' : '')
  const endpoint =
    base && !/^https?:\/\//i.test(path)
      ? `${base.replace(/\/+$/, '')}/${path.replace(/^\/+/, '')}`
      : path
  const url = new URL(endpoint, window.location.href)
  // URLSearchParams 负责中文等字符的编码。已有同名参数由 query 覆盖，0 和 false 会保留。
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== null && value !== undefined) url.searchParams.set(key, String(value))
  }

  const headers = new Headers(options.headers)
  // Accept 表示期望收到 JSON。Content-Type 表示发送的正文是 JSON，因此仅在发送正文时设置。
  if (!headers.has('Accept')) headers.set('Accept', 'application/json')
  if (json !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  if (session && !['GET', 'HEAD', 'OPTIONS'].includes(options.method?.toUpperCase() ?? 'GET')) {
    const csrfToken = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content
    if (import.meta.env.VITE_SHOWCASE === 'true' && !headers.has('X-CSRF-Token') && path.startsWith('/')) {
      const csrf = await request<{ token: string }>('/auth/csrf', { session: true })
      headers.set('X-CSRF-Token', csrf.token)
    } else if (csrfToken && !headers.has('X-CSRF-Token')) headers.set('X-CSRF-Token', csrfToken)
  }
  // options 中的 method、signal 等选项原样传给 fetch。未指定 method 时，fetch 默认用 GET。
  const response = await fetch(url, {
    credentials: session ? 'include' : undefined,
    ...options,
    headers,
    body: json === undefined ? undefined : JSON.stringify(json),
  })

  // HTTP 204 表示没有响应正文。这类接口调用时可用 request<void>()。
  if (response.status === 204) return undefined as T

  // 代理或服务器异常时可能返回 HTML 等内容。解析失败时仍保留 HTTP 状态码。
  const text = await response.text()
  let payload: unknown
  try {
    payload = JSON.parse(text)
  } catch {
    if (!response.ok) throw new ApiError(response.status)
    throw new ApiError(response.status, { message: '接口未返回有效的 JSON' })
  }

  const envelope = payload && typeof payload === 'object' ? payload : undefined
  // fetch 收到 4xx 或 5xx 响应时仍会正常返回 Response，由这里统一转换成 ApiError。
  if (!response.ok) throw new ApiError(response.status, envelope as ApiErrorBody | undefined)

  // HTTP 成功后还要检查后端的业务码。标准成功响应允许 data 为 null。
  if (envelope && 'code' in envelope && typeof envelope.code === 'string') {
    if (envelope.code === 'OK' && 'data' in envelope) return envelope.data as T
    if (envelope.code !== 'OK') throw new ApiError(response.status, envelope as ApiErrorBody)
  }

  if (allowBareResponse) return payload as T
  throw new ApiError(response.status, { message: '接口响应缺少有效的 code 或 data 字段' })
}
