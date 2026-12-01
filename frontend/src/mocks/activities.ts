import type { ActivityDetail, ActivityFilters } from '@/services/activity'

const activities: ActivityDetail[] = [
  {
    id: -1,
    title: '草地音乐会',
    coverImageUrl: '/images/campus-music.webp',
    description: '在草地上听校园乐队演出，和同学一起度过轻松的傍晚。',
    campus: '普陀校区',
    location: '校园草地',
    category: 'ART',
    startTime: '2026-12-05T18:30:00+08:00',
    endTime: '2026-12-05T20:00:00+08:00',
    participantCount: 38,
  },
  {
    id: -2,
    title: '周末同学会',
    coverImageUrl: '/images/landing-party.png',
    description: '带一款喜欢的桌游来，和新老朋友一起玩。',
    campus: '普陀校区',
    location: '学生活动室',
    category: 'OTHER',
    startTime: '2026-12-06T14:00:00+08:00',
    endTime: '2026-12-06T15:30:00+08:00',
    participantCount: 24,
  },
  {
    id: -3,
    title: '社团开放日',
    coverImageUrl: '/images/campus-club-fair.webp',
    description: '逛逛社团摊位，了解招新安排，找到想参加的社团。',
    campus: '闵行校区',
    location: '校园广场',
    category: 'CLUB',
    startTime: '2026-12-05T10:00:00+08:00',
    endTime: '2026-12-05T11:30:00+08:00',
    participantCount: 86,
  },
  {
    id: -4,
    title: '校园清洁志愿行动',
    coverImageUrl: '/images/campus-volunteers.webp',
    description: '领取手套和工具，一起整理教学楼周边的公共空间。',
    campus: '闵行校区',
    location: '教学楼广场',
    category: 'VOLUNTEER',
    startTime: '2026-12-06T09:00:00+08:00',
    endTime: '2026-12-06T10:30:00+08:00',
    participantCount: 31,
  },
  {
    id: -5,
    title: '临港社团交流会',
    coverImageUrl: '/images/campus-club-fair-portrait.webp',
    description: '认识不同社团的同学，聊聊下学期想一起做的活动。',
    campus: '临港校区',
    location: '学生活动室',
    category: 'CLUB',
    startTime: '2026-12-05T14:30:00+08:00',
    endTime: '2026-12-05T16:00:00+08:00',
    participantCount: 45,
  },
  {
    id: -6,
    title: '校园绿地志愿服务',
    coverImageUrl: '/images/campus-volunteers-portrait.webp',
    description: '和志愿者一起清理校园绿地，熟悉身边的公共空间。',
    campus: '临港校区',
    location: '校园绿地',
    category: 'VOLUNTEER',
    startTime: '2026-12-06T10:00:00+08:00',
    endTime: '2026-12-06T11:30:00+08:00',
    participantCount: 19,
  },
  {
    id: -7,
    title: '校园摄影漫步',
    coverImageUrl: '/images/campus-volunteers-portrait.webp',
    description: '沿着校园小路拍一组冬日照片，最后一起挑片交流。',
    campus: '普陀校区',
    location: '校园主路',
    category: 'ART',
    startTime: '2026-12-12T14:00:00+08:00',
    endTime: '2026-12-12T16:00:00+08:00',
    participantCount: 17,
  },
  {
    id: -8,
    title: '学院篮球友谊赛',
    coverImageUrl: '/images/landing-party.png',
    description: '来给学院球队加油，赛后还有投篮体验。',
    campus: '普陀校区',
    location: '室外篮球场',
    category: 'SPORTS',
    startTime: '2026-12-13T15:00:00+08:00',
    endTime: '2026-12-13T17:00:00+08:00',
    participantCount: 52,
  },
  {
    id: -9,
    title: 'AI 入门公开课',
    coverImageUrl: '/images/campus-club-fair-portrait.webp',
    description: '从身边的应用出发，了解生成式人工智能的基本概念。',
    campus: '闵行校区',
    location: '信息楼报告厅',
    category: 'LECTURE',
    startTime: '2026-12-12T14:30:00+08:00',
    endTime: '2026-12-12T16:00:00+08:00',
    participantCount: 68,
  },
  {
    id: -10,
    title: '校园创意挑战赛',
    coverImageUrl: '/images/campus-club-fair.webp',
    description: '和同学组队，为校园生活设计一个实用的小点子。',
    campus: '闵行校区',
    location: '创新实践中心',
    category: 'COMPETITION',
    startTime: '2026-12-13T10:00:00+08:00',
    endTime: '2026-12-13T12:00:00+08:00',
    participantCount: 34,
  },
  {
    id: -11,
    title: '操场夜跑集合',
    coverImageUrl: '/images/campus-volunteers.webp',
    description: '按自己的节奏跑几圈，第一次参加夜跑也可以报名。',
    campus: '临港校区',
    location: '田径场',
    category: 'SPORTS',
    startTime: '2026-12-12T19:00:00+08:00',
    endTime: '2026-12-12T20:00:00+08:00',
    participantCount: 26,
  },
  {
    id: -12,
    title: '冬日乐队排练开放场',
    coverImageUrl: '/images/campus-music-portrait.webp',
    description: '旁听学生乐队排练，也可以带乐器加入即兴合奏。',
    campus: '临港校区',
    location: '学生活动中心',
    category: 'ART',
    startTime: '2026-12-13T16:00:00+08:00',
    endTime: '2026-12-13T17:30:00+08:00',
    participantCount: 21,
  },
]

export function findMockActivity(id: string): ActivityDetail | undefined {
  return activities.find((activity) => String(activity.id) === id)
}

export function listMockActivities(filters: ActivityFilters, pageSize: number) {
  const keyword = filters.keyword?.trim().toLowerCase()
  const items = activities.filter((activity) => {
    const date = activity.startTime.slice(0, 10)
    const text = [activity.title, activity.description, activity.location].join(' ').toLowerCase()
    return (
      (!filters.campus || activity.campus === filters.campus) &&
      (!filters.category || activity.category === filters.category) &&
      (!filters.startDate || date >= filters.startDate) &&
      (!filters.endDate || date <= filters.endDate) &&
      (!keyword || text.includes(keyword))
    )
  })
  items.sort((a, b) => a.startTime.localeCompare(b.startTime))
  return { items, page: 1, pageSize, total: items.length, totalPages: items.length ? 1 : 0 }
}
