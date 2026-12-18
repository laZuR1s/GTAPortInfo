import { useEffect, useRef, useState, type ReactNode } from 'react'
import {
  Activity,
  ArrowUpRight,
  ChevronRight,
  CircleHelp,
  Cpu,
  Database,
  ExternalLink,
  Flame,
  Gauge,
  Gem,
  GitCompareArrows,
  Github,
  History,
  Martini,
  MoonStar,
  Orbit,
  Palmtree,
  Rabbit,
  Shield,
  Sparkles,
  Trophy,
  X,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import {
  change,
  date,
  keys,
  label,
  matched,
  mem,
  num,
  pct,
  version,
  type Dashboard,
  type Hardware,
  type Port,
  type Point,
} from './model'

const marks: Record<string, [LucideIcon, string]> = {
  vodka: [Martini, '#78deff'],
  'victory-bogdy': [Zap, '#bc8aff'],
  'vodka-rdna': [Flame, '#ff795c'],
  darlinglucia: [Gem, '#ff78b6'],
  'larp-amd': [Orbit, '#ffa455'],
  'larp-more-better': [Sparkles, '#79efc5'],
  'clancy-larp': [Shield, '#7baaff'],
  victoryx: [Activity, '#ff778f'],
  cnf: [Palmtree, '#42e2cb'],
  yotikz: [Rabbit, '#b38dff'],
  kelvaroq: [MoonStar, '#faaf4e'],
}
export function Logo({ p }: { p: Port }) {
  const [Icon, c] = marks[p.id] ?? [Cpu, '#ff6cb5']
  return (
    <span
      className="portIcon"
      style={{
        color: c,
        background: 'linear-gradient(140deg,' + c + '30,' + c + '0a)',
        borderColor: c + '39',
      }}
    >
      <Icon size={21} strokeWidth={2.2} />
    </span>
  )
}
export function Metric({ children, hint }: { children: ReactNode; hint?: string }) {
  return (
    <span className="metric">
      {children}
      {hint && <small>{hint}</small>}
    </span>
  )
}
export function Name({ d, p, open }: { d: Dashboard; p: Port; open: () => void }) {
  const tag = label(version(d, p))
  return (
    <button onClick={open} className="portName" title={p.name + ' · ' + tag}>
      <Logo p={p} />
      <span>
        <strong>{p.name}</strong>
        <small>{tag}</small>
      </span>
    </button>
  )
}
export function GitLink({ p, d, full = false }: { p: Port; d: Dashboard; full?: boolean }) {
  const v = version(d, p)
  const archive: Record<string, string> = {
    'victory-bogdy': 'ByBogdy/victory-bogdy',
    'larp-amd': 'iceboerg00/larp-amd',
  }
  const reason = !p.repo
    ? archive[p.id]
      ? 'Нет актуальной ссылки. Архив GitHub от 11.12.2026 — ' + archive[p.id]
      : 'PortWatch не указал GitHub'
    : v?.kind === 'blocked'
      ? 'Репозиторий заблокирован'
      : v?.kind === 'missing'
        ? 'Репозиторий недоступен'
        : ''
  if (reason)
    return (
      <span className={full ? 'muted' : 'action disabled'} title={reason} aria-label={reason}>
        {full ? reason : <Github size={18} />}
      </span>
    )
  return (
    <a
      className={full ? 'btn' : 'action'}
      href={'https://github.com/' + p.repo}
      target="_blank"
      rel="noreferrer"
      title={'GitHub · ' + p.repo}
    >
      <Github size={18} />
      {full && (
        <>
          GitHub <ArrowUpRight size={15} />
        </>
      )}
    </a>
  )
}
export function Modal({ title, close, children }: { title: string; close: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const el = ref.current!
    el.showModal()
    document.body.style.overflow = 'hidden'
    return () => {
      el.close()
      document.body.style.overflow = ''
    }
  }, [])
  return (
    <dialog
      ref={ref}
      aria-label={title}
      onCancel={close}
      onClick={(e) => {
        if (e.target === ref.current) close()
      }}
    >
      <div className="modalBody">
        <div className="modalHead">
          <h2>{title}</h2>
          <button aria-label="Закрыть" className="action" onClick={close}>
            <X size={21} />
          </button>
        </div>
        {children}
      </div>
    </dialog>
  )
}
export function Bar({ value }: { value: number }) {
  return (
    <span className="barBox">
      {pct(value)}
      <span className="track">
        <i style={{ width: pct(value) }} />
      </span>
    </span>
  )
}
function Trend({ points }: { points: Point[] }) {
  const [focus, setFocus] = useState<number>()
  if (points.length < 2)
    return <p>Пока один замер. График появится после следующего обновления данных Lab.</p>
  const low = Math.min(...points.map((p) => p.fps)) - 1
  const high = Math.max(...points.map((p) => p.fps)) + 1
  const x = (p: Point) => 12 + (496 * (p.at - points[0].at)) / (points.at(-1)!.at - points[0].at)
  const y = (p: Point) => 10 + (100 * (high - p.fps)) / (high - low)
  const path = points.map((p) => x(p) + ',' + y(p)).join(' ')
  const point = points[focus ?? points.length - 1] ?? points.at(-1)!
  const diff = change(points)!
  return (
    <>
      <div className="between">
        <strong>
          {num(point.fps)} FPS · {date(point.at)}
        </strong>
        <small className={diff.delta < 0 ? 'warn' : 'mint'}>
          {diff.delta > 0 ? '+' : ''}
          {num(diff.delta)} с {date(diff.since)}
        </small>
      </div>
      <svg role="img" aria-label="История FPS" className="chart" viewBox="0 0 520 128">
        <defs>
          <linearGradient id="fill" x1="0" y1="0" x2="0" y2="1">
            <stop stopColor="#fe67aa" stopOpacity=".34" />
            <stop offset="1" stopColor="#fe67aa" stopOpacity="0" />
          </linearGradient>
        </defs>
        {[10, 60, 110].map((h) => (
          <path key={h} stroke="#383441" strokeDasharray="5 5" d={'M10 ' + h + 'h500'} />
        ))}
        <polygon points={'12,124 ' + path + ' 508,124'} fill="url(#fill)" />
        <polyline points={path} fill="none" stroke="#ff78ac" strokeWidth="2.5" />
        {points.map((p, i) => (
          <circle
            key={p.at}
            cx={x(p)}
            cy={y(p)}
            r={point === p ? 5 : 3}
            fill="#ff90ba"
            onMouseEnter={() => setFocus(i)}
            onClick={() => setFocus(i)}
          />
        ))}
      </svg>
      <input
        type="range"
        className="slider"
        aria-label="Выбрать замер"
        min="0"
        max={points.length - 1}
        value={focus ?? points.length - 1}
        onChange={(e) => setFocus(+e.target.value)}
      />
      <div className="between">
        <small>{date(points[0].at)}</small>
        <small>{date(points.at(-1)!.at)}</small>
      </div>
      {point.release && <p>Последняя известная версия на GitHub к этой дате — {point.release}.</p>}
    </>
  )
}
function Stat({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="stat">
      <small>{label}</small>
      <b>{value}</b>
    </div>
  )
}

export function Details({
  d,
  p,
  selected,
  toggle,
}: {
  d: Dashboard
  p: Port
  selected: boolean
  toggle: () => void
}) {
  const v = version(d, p)
  return (
    <>
      <div className="between wrap">
        <span className="inline">
          <Logo p={p} />
          <span className="tag">
            {v?.link ? (
              <a href={v.link} target="_blank" rel="noreferrer">
                {label(v)} <ExternalLink size={13} />
              </a>
            ) : (
              label(v)
            )}
          </span>
        </span>
        <GitLink d={d} p={p} full />
      </div>
      <p>
        Замеры Lab от {date(d.lab.at)} объединяют отчёты по порту.{' '}
        {v?.checked ? 'GitHub проверен ' + date(v.checked * 1000) + '. ' : ''}Точные версии в отчётах не
        указаны.
      </p>
      <div className="stats">
        <Stat label="Рейтинг Lab" value={num(p.score) + '%'} />
        <Stat label="FPS Lab" value={num(p.fps)} />
        <Stat label="Графика" value={pct(p.graphics)} />
        <Stat label="Успешный запуск" value={pct(p.works)} />
        <Stat label="Вылеты / ч" value={num(p.crashes, 2)} />
        <Stat label="Тестировщики" value={num(p.testers, 0)} />
        <Stat label="ОЗУ" value={mem(p.ram, p.ramMin)} />
        <Stat label="Видеопамять" value={mem(p.vram, p.vramMin)} />
        <Stat
          label="Диапазон FPS"
          value={p.range.length === 2 ? p.range.map((x) => num(x)).join('–') : '—'}
        />
      </div>
      <h3>
        <History size={18} /> Динамика FPS
      </h3>
      <Trend key={p.id} points={d.history[p.id] ?? []} />
      <h3>
        <Gauge size={18} /> Результаты по системам
      </h3>
      <div className="splits">
        {Object.entries({ ...p.vendors, ...p.systems }).map(([key, s]) => (
          <div key={key} className="between">
            <b>{key}</b>
            <small>{s.reports} отч.</small>
            <b className="mint">{num(s.fps)} FPS</b>
          </div>
        ))}
      </div>
      <h3>Качество графики</h3>
      <div className="featureGrid">
        {Object.entries(p.features).map(([k, v]) => (
          <div key={k}>
            {keys[k] ?? k}
            <Bar value={v} />
          </div>
        ))}
      </div>
      {!Object.keys(p.features).length && <p>Разбивки по элементам графики нет.</p>}
      <p>
        {p.reports} отч. · С подтверждением — {p.evidence} ·{' '}
        <a className="link" href="https://portwatch-vi.xyz/lab/" target="_blank" rel="noreferrer">
          PortWatch Lab ↗
        </a>
      </p>
      <button className="btn primary wide" onClick={toggle}>
        <GitCompareArrows size={18} />
        {selected ? 'Убрать из сравнения' : 'Добавить к сравнению'}
      </button>
    </>
  )
}

export function Method({ d }: { d: Dashboard }) {
  const s = d.state
  return (
    <>
      <h3>
        <Database size={18} /> Источники
      </h3>
      <p>
        <a
          className="link"
          target="_blank"
          rel="noreferrer"
          href="https://portwatch-vi.xyz/data/community.json"
        >
          PortWatch Lab ↗
        </a>{' '}
        · {date(d.lab.at)} · {status(s.lab)}
      </p>
      <p>
        <a className="link" target="_blank" rel="noreferrer" href="https://portwatch-vi.xyz/api/lab/samples">
          Замеры на ПК ↗
        </a>{' '}
        · {date(d.samplesAt)} · {status(s.hardware)}
      </p>
      <p>
        GitHub REST API · {status(s.github)}.{' '}
        {s.online ? 'Проверка каждые 30 минут.' : 'Автоматическое обновление отключено.'} При сбое показываем
        последние сохранённые данные.
      </p>
      <h3>
        <Trophy size={18} /> Как формируется рейтинг
      </h3>
      <p>
        В списке активные играбельные порты с 25 и более тестировщиками в режиме RT, замерами FPS, качества
        графики и памяти. Сначала показываем десять лучших по общей оценке Lab. В ней учитываются скорость,
        полнота отрисовки и расход памяти.
      </p>
      <p>
        Стандарт теста — 1440p с масштабированием до 4K, трассировка лучей включена, генерация кадров
        выключена. FPS Lab — оценка для уровня RTX 4070 и Ryzen 7 7700X. Графика показывает полноту отрисовки
        относительно консоли. Успешный запуск и вылеты в час отражают разные аспекты стабильности.
      </p>
      <h3>
        <CircleHelp size={18} /> Что меняют фильтры
      </h3>
      <p>
        При выборе AMD или NVIDIA меняется FPS и порядок по нему. Остальные метрики общие. Открыть подробности
        можно по названию порта. В истории учтены только замеры с RT, в том числе{' '}
        <a
          className="link"
          href="https://github.com/4lwayz/portwatch-vi/blob/main/data/community.json"
          target="_blank"
          rel="noreferrer"
        >
          архив за 11 декабря ↗
        </a>
        .
      </p>
      <p>
        Указываем последний релиз GitHub, при его отсутствии — тег или коммит. Версия в тестах может
        отличаться. Ссылки ведут на сторонние проекты. GTAPortInfo не проверяет безопасность их файлов.
      </p>
    </>
  )
}
function status(value: string) {
  return value === 'ok'
    ? 'проверено'
    : value === 'cached'
      ? 'сбой обновления, сохранённая копия'
      : 'сохранённая копия'
}

type Shared = { d: Dashboard; open: (p: Port) => void }
export function Compare({ d, picked, toggle, open }: { picked: Port[]; toggle: (p: Port) => void } & Shared) {
  const rows: [string, (p: Port) => ReactNode][] = [
    ['Рейтинг Lab', (p) => num(p.score) + '%'],
    ['FPS Lab', (p) => <b className="mint">{num(p.fps)}</b>],
    ['FPS · NVIDIA', (p) => num(p.vendors.NVIDIA?.fps)],
    ['FPS · AMD', (p) => num(p.vendors.AMD?.fps)],
    ['Графика', (p) => pct(p.graphics)],
    ['Успешный запуск', (p) => pct(p.works)],
    ['Вылеты / ч', (p) => num(p.crashes, 2)],
    ['Видеопамять', (p) => mem(p.vram, p.vramMin)],
    ['ОЗУ', (p) => mem(p.ram, p.ramMin)],
    ['Тестировщики', (p) => p.testers],
    ...Object.entries(keys).map(([k, v]): [string, (p: Port) => ReactNode] => [v, (p) => pct(p.features[k])]),
    ['Исходный код', (p) => <GitLink d={d} p={p} />],
  ]
  return (
    <section>
      <div className="sectionHead">
        <h2>Сравнение</h2>
        <small>{picked.length} из 4</small>
      </div>
      <div className="chips">
        {d.lab.ports.map((p) => (
          <button key={p.id} aria-pressed={picked.includes(p)} className="btn" onClick={() => toggle(p)}>
            {p.name}
            {picked.includes(p) && <X size={14} />}
          </button>
        ))}
      </div>
      {!picked.length ? (
        <div className="empty">
          <GitCompareArrows />
          <h3>Выберите до четырёх портов</h3>
          <p>Нажмите на названия выше, чтобы сравнить характеристики.</p>
        </div>
      ) : (
        <div className="panel scroll">
          <table className="compare">
            <thead>
              <tr>
                <th>Показатель</th>
                {picked.map((p) => (
                  <th key={p.id}>
                    <Name p={p} d={d} open={() => open(p)} />
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.map(([k, fn]) => (
                <tr key={k}>
                  <td>{k}</td>
                  {picked.map((p) => (
                    <td key={p.id}>{fn(p)}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
export function Computer({
  d,
  open,
  samples,
  failed,
  retry,
}: Shared & { samples?: Hardware; failed: boolean; retry: () => void }) {
  const [gpu, setGpu] = useState(localStorage.getItem('gpu') ?? '')
  const [cpu, setCpu] = useState(localStorage.getItem('cpu') ?? '')
  const [ram, setRam] = useState(localStorage.getItem('ram') ?? '')
  useEffect(() => {
    localStorage.setItem('gpu', gpu)
    localStorage.setItem('cpu', cpu)
    localStorage.setItem('ram', ram)
  }, [gpu, cpu, ram])
  if (!samples)
    return (
      <div className="empty">
        {failed ? (
          <button className="btn" onClick={retry}>
            Повторить загрузку замеров
          </button>
        ) : (
          'Загружаем замеры…'
        )}
      </div>
    )
  const ids = new Set(d.lab.ports.map((p) => p.id))
  const rows = samples.rows.filter((r) => ids.has(r.id))
  const gpus = [...new Set(rows.map((r) => r.gpu))].sort()
  const cpus = [...new Set(rows.filter((r) => r.gpu === gpu && r.cpu).map((r) => r.cpu))].sort()
  const rams = [
    ...new Set(rows.filter((r) => r.gpu === gpu && (!cpu || r.cpu === cpu) && r.ram > 0).map((r) => r.ram)),
  ].sort((a, b) => a - b)
  const results = matched(d.lab.ports, rows, gpu, cpu, ram)
  return (
    <section>
      <div className="sectionHead">
        <h2>Мой ПК</h2>
        <small>Замеры от {date(samples.at)}</small>
      </div>
      <div className="panel pc">
        <label>
          Видеокарта
          <select
            value={gpu}
            onChange={(e) => {
              setGpu(e.target.value)
              setCpu('')
              setRam('')
            }}
          >
            <option value="">Выберите GPU</option>
            {gpus.map((x) => (
              <option key={x}>{x}</option>
            ))}
          </select>
        </label>
        <label>
          Процессор
          <select
            value={cpu}
            disabled={!gpu}
            onChange={(e) => {
              setCpu(e.target.value)
              setRam('')
            }}
          >
            <option value="">Все процессоры</option>
            {cpus.map((x) => (
              <option key={x}>{x}</option>
            ))}
          </select>
        </label>
        <label>
          Оперативная память
          <select value={ram} disabled={!gpu} onChange={(e) => setRam(e.target.value)}>
            <option value="">Любой объём</option>
            {rams.map((x) => (
              <option key={x} value={x}>
                {x} ГБ
              </option>
            ))}
          </select>
        </label>
      </div>
      <p>
        Медиана замеров в игровом мире за {samples.days} дн. по выбранным компонентам. Для 1% low используем
        только отчёты с этим показателем. Малые выборки помечены цветом.
      </p>
      {!results.length ? (
        <div className="empty">
          <Cpu />
          <h3>{gpu ? 'Совпадений нет' : 'Укажите видеокарту'}</h3>
          <p>
            {gpu
              ? 'Попробуйте убрать ограничение по памяти или процессору.'
              : 'Покажем замеры на такой же модели. Процессор и память можно уточнить отдельно.'}
          </p>
        </div>
      ) : (
        <div className="panel scroll">
          <table className="pcTable">
            <thead>
              <tr>
                <th>Порт</th>
                <th>FPS</th>
                <th>1% low</th>
                <th>Замеры</th>
                <th>Графика Lab</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {results.map(({ port: p, fps, low, lowCount, n }) => (
                <tr key={p.id}>
                  <td>
                    <Name p={p} d={d} open={() => open(p)} />
                  </td>
                  <td className="mint">{num(fps)}</td>
                  <td>
                    <Metric hint={lowCount ? lowCount + ' отч.' : ''}>{num(low)}</Metric>
                  </td>
                  <td className={n < 5 ? 'warn' : ''}>
                    {n}
                    {n < 5 ? ' · мало' : ''}
                  </td>
                  <td>
                    <Bar value={p.graphics} />
                  </td>
                  <td>
                    <button className="action" aria-label={'Подробнее о ' + p.name} onClick={() => open(p)}>
                      <ChevronRight size={17} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
