export type Vendor = 'Все' | 'NVIDIA' | 'AMD'
export type Screen = 'Рейтинг' | 'Сравнение' | 'Мой ПК'
export interface Version {
  repo: string
  version: string | null
  kind: string
  link: string | null
  checked: number
}
export interface Point {
  at: number
  score: number
  fps: number
  release: string | null
}
export interface Split {
  fps: number | null
  reports: number
}
export interface Port {
  id: string
  name: string
  repo: string | null
  fps: number
  score: number
  graphics: number
  ram: number
  vram: number
  ramMin: boolean
  vramMin: boolean
  testers: number
  reports: number
  evidence: number
  works: number | null
  crashes: number | null
  features: Record<string, number>
  vendors: Record<string, Split>
  systems: Record<string, Split>
  range: number[]
}
export interface Dashboard {
  lab: { at: number; testers: number; reports: number; ports: Port[] }
  versions: Record<string, Version>
  history: Record<string, Point[]>
  samplesAt: number
  state: {
    online: boolean
    running: boolean
    attempted: number
    lab: string
    hardware: string
    github: string
  }
}
export interface Sample {
  id: string
  gpu: string
  cpu: string
  ram: number
  fps: number
  low: number | null
}
export interface Hardware {
  at: number
  days: number
  rows: Sample[]
}
export type Sort = 'score' | 'fps' | 'graphics' | 'works' | 'crashes' | 'testers' | 'vram'
export const keys: Record<string, string> = {
  lighting: 'Освещение',
  shadows: 'Тени',
  textures: 'Текстуры',
  characters: 'Персонажи',
  vegetation: 'Растительность',
  water: 'Вода',
  sky: 'Небо',
  reflections: 'Отражения',
  raytracing: 'Трассировка лучей',
  vehicles: 'Транспорт',
  hud: 'Интерфейс',
}
export const num = (n: number | null | undefined, digits = 1) =>
  n == null
    ? '—'
    : n.toLocaleString('ru-RU', { minimumFractionDigits: digits, maximumFractionDigits: digits })
export const pct = (n: number | null | undefined) => (n == null ? '—' : Math.round(n * 100) + '%')
export const mem = (n: number, min = false) => (min ? '≥ ' : '') + num(n, Number.isInteger(n) ? 0 : 1) + ' ГБ'
export const date = (ms: number) =>
  new Date(ms).toLocaleString('ru-RU', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })
export const version = (d: Dashboard, p: Port) => (p.repo ? d.versions[p.repo] : undefined)
export function label(v?: Version) {
  if (v?.kind === 'blocked') return 'Доступ закрыт'
  if (!v?.version) return 'Версия неизвестна'
  return (v.kind === 'commit' ? '#' : v.kind === 'tag' ? 'Тег ' : '') + v.version
}
export function fps(p: Port, vendor: Vendor) {
  return vendor === 'Все' ? p.fps : (p.vendors[vendor]?.fps ?? null)
}
export function rank(
  ports: Port[],
  vendor: Vendor,
  sort: Sort,
  desc: boolean,
  query: string,
  vram: number,
  min: number,
) {
  const value = (p: Port) => (sort === 'fps' ? fps(p, vendor) : p[sort])
  return ports
    .filter(
      (p) =>
        p.name.toLowerCase().includes(query.trim().toLowerCase()) &&
        fps(p, vendor) != null &&
        (!vram || p.vram <= vram) &&
        (fps(p, vendor) ?? 0) >= min,
    )
    .sort((a, b) => {
      const x = value(a),
        y = value(b)
      return x == null ? (y == null ? 0 : 1) : y == null ? -1 : desc ? y - x : x - y
    })
}
export function median(ns: number[]) {
  if (!ns.length) return null
  const sorted = [...ns].sort((a, b) => a - b)
  const i = Math.floor(ns.length / 2)
  return ns.length % 2 ? sorted[i] : (sorted[i - 1] + sorted[i]) / 2
}
export function matched(ports: Port[], samples: Sample[], gpu: string, cpu: string, ram: string) {
  return ports
    .flatMap((port) => {
      const matches = samples.filter(
        (s) =>
          s.id === port.id && s.gpu === gpu && (!cpu || cpu === s.cpu) && (!ram || s.ram === Number(ram)),
      )
      if (!matches.length) return []
      const lows = matches.flatMap((s) => (s.low == null ? [] : [s.low]))
      return [
        {
          port,
          n: matches.length,
          fps: median(matches.map((s) => s.fps))!,
          low: median(lows),
          lowCount: lows.length,
        },
      ]
    })
    .sort((a, b) => b.fps - a.fps || b.n - a.n)
}
export function change(points: Point[] = []) {
  if (points.length < 2) return null
  const last = points[points.length - 1]
  const first = points.filter((t) => t.at <= last.at - 86400000).at(-1) ?? points[points.length - 2]
  return { delta: Math.round((last.fps - first.fps) * 10) / 10, since: first.at }
}
export function newVersions(data: Dashboard, previous: Record<string, string>) {
  const versions = { ...previous }
  const news: string[] = []
  for (const p of data.lab.ports) {
    const v = version(data, p)?.version
    if (!v || !p.repo) continue
    if (previous[p.repo] && previous[p.repo] !== v) news.push(p.name + ' · ' + previous[p.repo] + ' → ' + v)
    versions[p.repo] = v
  }
  return { versions, news }
}
