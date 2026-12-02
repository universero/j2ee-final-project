/** Keep return targets inside known app pages, including their filters/query. */
export function activityReturnPath(value: unknown): string {
  if (typeof value !== 'string' || /[\\\u0000-\u0020]/.test(value)) return '/explore'
  const path = value.split(/[?#]/)[0]
  return ['/', '/home', '/explore', '/me/activities', '/create'].includes(path!) ||
    /^\/activities\/[^/]+\/edit$/.test(path!)
    ? value
    : '/explore'
}
