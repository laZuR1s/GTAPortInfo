import { useEffect, useState, useCallback } from 'react'
import { createRoot } from 'react-dom/client'
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Bell,
  Check,
  ChevronDown,
  ChevronRight,
  CircleHelp,
  ClipboardList,
  GitCompareArrows,
  Layers3,
  Monitor,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Trophy,
  UsersRound,
  X,
} from 'lucide-react'
import '@fontsource-variable/manrope'
import '@fontsource-variable/unbounded'
import './style.css'
import {
  date,
  fps,
  newVersions,
  num,
  pct,
  rank,
  type Dashboard,
  type Hardware,
  type Port,
  type Screen,
  type Sort,
  type Vendor,
} from './model'
import { Bar, Compare, Computer, Details, GitLink, Method, Metric, Modal, Name } from './components'

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const response = await fetch('/api/' + url, {
    cache: 'no-store',
    signal: AbortSignal.timeout(12000),
    ...options,
  })
  if (!response.ok) throw Error('API ' + response.status)
  return await response.json()
}
function saved<T>(key: string, initial: T): T {
  try {
    return JSON.parse(localStorage.getItem(key) ?? 'null') ?? initial
  } catch {
    return initial
  }
}
const tabs = [
  { text: 'Рейтинг', icon: Trophy },
  { text: 'Сравнение', icon: GitCompareArrows },
  { text: 'Мой ПК', icon: Monitor },
] as const
const cols: [Sort, string, string][] = [
  ['score', 'Рейтинг', 'Общая оценка PortWatch Lab'],
  ['fps', 'FPS', 'Кадров в секунду'],
  ['graphics', 'Графика', 'Полнота отрисовки'],
  ['works', 'Запуск', 'Доля успешных запусков'],
  ['crashes', 'Вылеты / ч', 'Число вылетов за час'],
  ['testers', 'Тестеры', 'Тестировщики в режиме RT'],
]
function App() {
  const [d, setD] = useState<Dashboard>()
  const [error, setError] = useState(false)
  const [samples, setSamples] = useState<Hardware>()
  const [sampleError, setSampleError] = useState(false)
  const [screen, setScreen] = useState<Screen>('Рейтинг')
  const [modal, setModal] = useState<'help' | 'alerts' | 'filters' | 'details' | null>(null)
  const [detail, setDetail] = useState<Port>()
  const [selected, setSelected] = useState<string[]>(() => saved('compare', []))
  const [vendor, setVendor] = useState<Vendor>('Все')
  const [sort, setSort] = useState<Sort>('score')
  const [desc, setDesc] = useState(true)
  const [all, setAll] = useState(false)
  const [query, setQuery] = useState('')
  const [vram, setVram] = useState(0)
  const [minimum, setMinimum] = useState(0)
  const [toast, setToast] = useState('')
  const [news, setNews] = useState<string[]>(() => saved('news', []))
  const [notify, setNotify] = useState(() => saved('notify', false))
  const [read, setRead] = useState(() => saved('seen', ''))
  const [pending, setPending] = useState(false)
  const load = useCallback(async () => {
    try {
      const data = await api<Dashboard>('dashboard')
      setD(data)
      setError(false)
      const updates = newVersions(data, saved('versions', {}))
      localStorage.setItem('versions', JSON.stringify(updates.versions))
      if (updates.news.length) {
        const items = updates.news.map((x) => date(Date.now()) + ' · ' + x)
        const list = [...items, ...saved<string[]>('news', [])].slice(0, 40)
        setNews(list)
        localStorage.setItem('news', JSON.stringify(list))
        setToast('Новые версии · ' + updates.news.join(', '))
        if (saved('notify', false) && 'Notification' in window && Notification.permission === 'granted') {
          try {
            new Notification('Обновления портов', { body: updates.news.join(', '), icon: '/mark.svg' })
          } catch {}
        }
      }
    } catch {
      setError(true)
    }
  }, [])
  const loadHardware = useCallback(async () => {
    setSampleError(false)
    try {
      setSamples(await api<Hardware>('samples'))
    } catch {
      setSampleError(true)
    }
  }, [])
  useEffect(() => {
    load()
  }, [load])
  useEffect(() => {
    const timer = setInterval(load, d?.state.running ? 2500 : error ? 12000 : 60000)
    window.addEventListener('focus', load)
    return () => {
      clearInterval(timer)
      window.removeEventListener('focus', load)
    }
  }, [d?.state.running, error, load])
  useEffect(() => {
    if (screen === 'Мой ПК') loadHardware()
  }, [screen, d?.samplesAt, loadHardware])
  useEffect(() => {
    if (!toast) return
    const t = setTimeout(() => setToast(''), 3500)
    return () => clearTimeout(t)
  }, [toast])
  const refresh = async () => {
    setPending(true)
    try {
      const r = await api<{ started: boolean }>('refresh', {
        method: 'POST',
        headers: { 'X-GTAPortInfo': 'refresh' },
      })
      setToast(
        r.started
          ? 'Проверяем источники…'
          : d?.state.online
            ? 'Проверка уже выполнялась в последнюю минуту'
            : 'Автообновление отключено',
      )
      await load()
    } catch {
      setToast('Не удалось связаться с сервером')
    } finally {
      setPending(false)
    }
  }
  if (!d)
    return (
      <div className="empty start">
        <img src="/mark.svg" width="54" alt="GTAPortInfo" />
        <h3>{error ? 'Сервер не отвечает' : 'Загрузка рейтинга…'}</h3>
        {error && (
          <button className="btn" onClick={load}>
            Повторить
          </button>
        )}
      </div>
    )
  const { lab, state } = d
  const ports = rank(lab.ports, vendor, sort, desc, query, vram, minimum)
  const picked = selected.flatMap((id) => lab.ports.filter((p) => p.id === id))
  const busy = state.running || pending
  const cached = error || state.lab !== 'ok' || Date.now() - lab.at > 7200000
  const filterCount = Number(!!vram) + Number(!!minimum)
  const toggle = (p: Port) => {
    const exists = picked.includes(p)
    if (!exists && picked.length >= 4) {
      setToast('Можно сравнивать до четырёх портов')
      return
    }
    const next = (exists ? picked.filter((port) => port !== p) : [...picked, p]).map((o) => o.id)
    setSelected(next)
    localStorage.setItem('compare', JSON.stringify(next))
  }
  const open = (p: Port) => {
    setDetail(p)
    setModal('details')
  }
  const current = lab.ports.find((p) => p.id === detail?.id)
  const close = () => setModal(null)
  const reset = () => {
    setVram(0)
    setMinimum(0)
    setVendor('Все')
    setSort('score')
    setDesc(true)
    setQuery('')
    setAll(false)
  }
  const chooseSort = (key: Sort) => {
    setSort(key)
    setDesc(key === sort ? !desc : !['crashes', 'vram'].includes(key))
  }
  const alerts = () => {
    setRead(news[0] ?? '')
    localStorage.setItem('seen', JSON.stringify(news[0] ?? ''))
    setModal('alerts')
  }
  const enable = async () => {
    const next = !notify
    if (next && (!('Notification' in window) || (await Notification.requestPermission()) !== 'granted')) {
      setToast('Уведомления браузера недоступны. История сохранится здесь.')
      return
    }
    setNotify(next)
    localStorage.setItem('notify', JSON.stringify(next))
  }
  return (
    <>
      <header>
        <div className="shell head">
          <button
            className="brand"
            aria-label="GTAPortInfo · На главную"
            onClick={() => {
              reset()
              setScreen('Рейтинг')
            }}
          >
            <img src="/mark.svg" alt="" />
            <span>
              GTAPort<i>Info</i>
            </span>
          </button>
          <nav>
            {tabs.map(({ text, icon: Icon }) => (
              <button key={text} aria-pressed={screen === text} onClick={() => setScreen(text)}>
                <Icon size={17} />
                {text}
                {text === 'Сравнение' && picked.length > 0 && <b>{picked.length}</b>}
              </button>
            ))}
          </nav>
          <div className="headActions">
            <button
              className="sync"
              onClick={refresh}
              title={'PortWatch Lab · ' + date(lab.at) + ' · Обновить данные'}
              disabled={busy}
            >
              <i className={cached ? 'dot stale' : 'dot'} />
              {busy
                ? 'Проверка…'
                : cached
                  ? 'Снимок · ' + date(lab.at)
                  : 'Обновлено в ' +
                    new Date(lab.at).toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' })}
            </button>
            <button
              className="action"
              title="Источники и методика"
              aria-label="Источники и методика"
              onClick={() => setModal('help')}
            >
              <CircleHelp size={20} />
            </button>
            <button className="action" title="Уведомления" aria-label="Уведомления" onClick={alerts}>
              <Bell size={20} />
              {!!news.length && read !== news[0] && <i />}
            </button>
          </div>
        </div>
      </header>
      <main className="shell">
        {screen === 'Рейтинг' && (
          <div className="hero">
            <div className="kicker">
              <span /> МОНИТОРИНГ ПОРТОВ
            </div>
            <h1>
              GTA VI <em>на ПК</em>
            </h1>
            <div className="facts">
              <span>
                <Layers3 />
                {lab.ports.length} <small>портов</small>
              </span>
              <span>
                <UsersRound />
                {num(lab.testers, 0)} <small>тестеров</small>
              </span>
              <span>
                <ClipboardList />
                {num(lab.reports, 0)} <small>отчётов</small>
              </span>
            </div>
          </div>
        )}
        {error && <p className="warn">Нет связи с сервером. Показаны данные последней загрузки.</p>}
        {screen === 'Рейтинг' && (
          <section>
            <div className="sectionHead tools">
              <h2>{query || filterCount ? 'Результаты' : all ? 'Все порты' : 'Топ-10'}</h2>
              <div className="segments">
                {(['Все', 'NVIDIA', 'AMD'] as Vendor[]).map((x) => (
                  <button
                    key={x}
                    aria-pressed={vendor === x}
                    onClick={() => {
                      setVendor(x)
                      setSort(x === 'Все' ? 'score' : 'fps')
                      setDesc(true)
                    }}
                  >
                    {x === 'Все' ? 'Все GPU' : x}
                  </button>
                ))}
              </div>
              <div className="search">
                <Search size={17} />
                <input
                  type="search"
                  placeholder="Найти порт"
                  aria-label="Найти порт"
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                />
              </div>
              <button className="btn filter" onClick={() => setModal('filters')} aria-label="Фильтры">
                <SlidersHorizontal size={16} />
                <span>Фильтры</span>
                {filterCount > 0 && <b>{filterCount}</b>}
              </button>
            </div>
            {(filterCount > 0 || vendor !== 'Все') && (
              <div className="applied">
                {vendor !== 'Все' && <span>FPS по {vendor} · остальные метрики общие</span>}
                {vram > 0 && <span>VRAM до {vram} ГБ</span>}
                {minimum > 0 && <span>От {minimum} FPS</span>}
                <button onClick={reset}>
                  Сбросить <X size={13} />
                </button>
              </div>
            )}
            <div className="panel">
              <div className="scroll">
                <table className="ranking">
                  <thead>
                    <tr>
                      <th className="place">#</th>
                      <th>Порт / Версия</th>
                      {cols.map(([key, title, tip]) => (
                        <th key={key} aria-sort={sort === key ? (desc ? 'descending' : 'ascending') : 'none'}>
                          <button
                            onClick={() => chooseSort(key)}
                            title={tip}
                            className={sort === key ? 'active' : ''}
                          >
                            {title}
                            {sort === key ? desc ? <ArrowDown /> : <ArrowUp /> : <ArrowUpDown />}
                          </button>
                        </th>
                      ))}
                      <th className="links">
                        <span>Действия</span>
                        <GitCompareArrows size={16} aria-label="Сравнить" />
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {ports.slice(0, all || query || filterCount ? undefined : 10).map((p, i) => {
                      const added = picked.includes(p)
                      const count = vendor === 'Все' ? undefined : p.vendors[vendor]?.reports
                      return (
                        <tr
                          key={p.id}
                          onClick={(e) => {
                            if (!(e.target as HTMLElement).closest('button,a,.disabled')) open(p)
                          }}
                        >
                          <td className="place">
                            <span className={'rank r' + i}>{i + 1}</span>
                          </td>
                          <td>
                            <Name p={p} d={d} open={() => open(p)} />
                          </td>
                          <td>
                            <b className="score">{num(p.score)}%</b>
                          </td>
                          <td>
                            <Metric hint={count ? count + ' отч.' : ''}>
                              <strong className="mint">{num(fps(p, vendor))}</strong>
                            </Metric>
                          </td>
                          <td>
                            <Bar value={p.graphics} />
                          </td>
                          <td>{pct(p.works)}</td>
                          <td>{num(p.crashes, 2)}</td>
                          <td>{p.testers}</td>
                          <td>
                            <div className="actions">
                              <GitLink d={d} p={p} />
                              <button
                                className="action"
                                aria-label={(added ? 'Убрать из сравнения ' : 'Сравнить ') + p.name}
                                title={added ? 'Убрать из сравнения' : 'Добавить к сравнению'}
                                aria-pressed={added}
                                onClick={() => toggle(p)}
                              >
                                {added ? <Check size={17} /> : <GitCompareArrows size={18} />}
                              </button>
                              <button
                                className="action go"
                                title="Подробнее"
                                aria-label={'Подробнее о ' + p.name}
                                onClick={() => open(p)}
                              >
                                <ChevronRight size={18} />
                              </button>
                            </div>
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
              {ports.length === 0 && (
                <div className="empty">
                  <Search />
                  <h3>Портов по этим условиям нет</h3>
                  <button className="btn" onClick={reset}>
                    Сбросить фильтры
                  </button>
                </div>
              )}
              {ports.length > 10 && !query && !filterCount && (
                <button className="showAll" onClick={() => setAll(!all)}>
                  {all ? 'Вернуться к топ-10' : 'Показать все порты (' + ports.length + ')'}
                  <ChevronDown size={16} className={all ? 'flip' : ''} />
                </button>
              )}
            </div>
          </section>
        )}
        {screen === 'Сравнение' && <Compare d={d} picked={picked} open={open} toggle={toggle} />}
        {screen === 'Мой ПК' && (sampleError || state.hardware === 'cached') && (
          <p className="warn">Свежие замеры ПК недоступны. Проверьте дату данных.</p>
        )}
        {screen === 'Мой ПК' && (
          <Computer d={d} samples={samples} failed={sampleError} retry={loadHardware} open={open} />
        )}
        <footer>
          <button onClick={() => setModal('help')} className="inline">
            <CircleHelp size={16} /> Источники и методика
          </button>
          <div className="inline">
            <i className={cached ? 'dot stale' : 'dot'} />
            {cached ? 'Снимок Lab' : 'PortWatch Lab'} · {date(lab.at)}
            <button
              className="action"
              title="Обновить данные"
              aria-label="Обновить данные"
              onClick={refresh}
              disabled={busy}
            >
              <RefreshCw size={15} className={busy ? 'spin' : ''} />
            </button>
          </div>
        </footer>
      </main>
      {screen === 'Рейтинг' && picked.length > 0 && (
        <div className="tray">
          <button onClick={() => setScreen('Сравнение')}>
            <GitCompareArrows size={18} /> Сравнить ({picked.length}) <ChevronRight size={16} />
          </button>
          <button
            aria-label="Очистить сравнение"
            onClick={() => {
              setSelected([])
              localStorage.removeItem('compare')
            }}
          >
            <X size={16} />
          </button>
        </div>
      )}
      {modal === 'details' && current && (
        <Modal title={current.name} close={close}>
          <Details
            d={d}
            p={current}
            selected={picked.includes(current)}
            toggle={() => {
              toggle(current)
              close()
            }}
          />
        </Modal>
      )}
      {modal === 'help' && (
        <Modal title="Данные и методика" close={close}>
          <Method d={d} />
        </Modal>
      )}
      {modal === 'filters' && (
        <Modal title="Фильтры" close={close}>
          <div className="form">
            <label>
              Минимальный FPS
              <select value={minimum} onChange={(e) => setMinimum(+e.target.value)}>
                {[0, 15, 20, 24, 25, 28, 30, 45, 60].map((x) => (
                  <option value={x} key={x}>
                    {x ? x + ' FPS' : 'Любой'}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Расход видеопамяти
              <select value={vram} onChange={(e) => setVram(+e.target.value)}>
                {[0, 6, 8, 10, 12, 16, 24, 32].map((x) => (
                  <option value={x} key={x}>
                    {x ? 'До ' + x + ' ГБ' : 'Без ограничений'}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Сортировка
              <select value={sort} onChange={(e) => chooseSort(e.target.value as Sort)}>
                {[...cols, ['vram', 'Видеопамять']].map(([k, t]) => (
                  <option value={k} key={k}>
                    {t}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Порядок
              <select value={desc ? 'desc' : 'asc'} onChange={(e) => setDesc(e.target.value === 'desc')}>
                <option value="desc">По убыванию</option>
                <option value="asc">По возрастанию</option>
              </select>
            </label>
          </div>
          <div className="between">
            <button className="btn" onClick={reset}>
              Сбросить
            </button>
            <button className="btn primary" onClick={close}>
              Показать ({ports.length})
            </button>
          </div>
        </Modal>
      )}
      {modal === 'alerts' && (
        <Modal title="Уведомления" close={close}>
          <p>
            Здесь появятся новые версии портов после первой проверки. Пока приложение открыто, можно получать
            уведомления браузера. При следующем запуске проверим пропущенные обновления.
          </p>
          <button className="btn" onClick={enable}>
            <Bell size={16} />
            {notify ? 'Отключить уведомления браузера' : 'Включить уведомления браузера'}
          </button>
          <h3>Новые версии</h3>
          {news.length ? (
            news.map((item) => <p key={item}>{item}</p>)
          ) : (
            <p>С последней проверки изменений нет.</p>
          )}
        </Modal>
      )}
      {toast && (
        <div role="status" className="toast">
          {toast}
        </div>
      )}
    </>
  )
}
createRoot(document.getElementById('root')!).render(<App />)
