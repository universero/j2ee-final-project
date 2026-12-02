const campusTime = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai',
  month: 'numeric',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})

export function formatActivityTime(startTime: string): string {
  return campusTime.format(new Date(startTime))
}

const campusDate = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Shanghai',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

/** 返回活动在校区时区中的 YYYY-MM-DD，用于日历分组。 */
export function getActivityDate(time: string): string {
  return campusDate.format(new Date(time))
}
