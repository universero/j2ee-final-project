// Store stable keys, never arbitrary CSS supplied by a user.
export const activityFonts = [
  {
    id: 'sans',
    name: '经典黑体',
    family: '"PingFang SC", "Microsoft YaHei", "Noto Sans CJK SC", sans-serif',
  },
  { id: 'serif', name: '文艺宋体', family: '"Songti SC", "SimSun", "Noto Serif CJK SC", serif' },
  { id: 'kai', name: '手写楷体', family: '"Kaiti SC", "STKaiti", "KaiTi", "Songti SC", serif' },
] as const
export function activityTitleFont(key?: string) {
  return activityFonts.find((font) => font.id === key)?.family ?? activityFonts[0].family
}
