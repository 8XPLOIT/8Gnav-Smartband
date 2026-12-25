const MANEUVER_MAP = {
  STRAIGHT: { icon: '/common/arrows/STRAIGHT.png', urgentIcon: '/common/arrows/STRAIGHT.png', label: 'LURUS', color: '#F5F5F7' },
  LEFT: { icon: '/common/arrows/LEFT.png', urgentIcon: '/common/arrows/LEFT_RED.png', label: 'BELOK KIRI', color: '#F5F5F7' },
  RIGHT: { icon: '/common/arrows/RIGHT.png', urgentIcon: '/common/arrows/RIGHT_RED.png', label: 'BELOK KANAN', color: '#F5F5F7' },
  SLIGHT_LEFT: { icon: '/common/arrows/SLIGHT_LEFT.png', urgentIcon: '/common/arrows/SLIGHT_LEFT_RED.png', label: 'AGAK KIRI', color: '#F5F5F7' },
  SLIGHT_RIGHT: { icon: '/common/arrows/SLIGHT_RIGHT.png', urgentIcon: '/common/arrows/SLIGHT_RIGHT_RED.png', label: 'AGAK KANAN', color: '#F5F5F7' },
  UTURN: { icon: '/common/arrows/UTURN.png', urgentIcon: '/common/arrows/UTURN_RED.png', label: 'PUTAR BALIK', color: '#EF4444' },
  ROUNDABOUT: { icon: '/common/arrows/ROUNDABOUT.png', urgentIcon: '/common/arrows/ROUNDABOUT_RED.png', label: 'BUNDARAN', color: '#EF4444' },
  ARRIVE: { icon: '/common/arrows/ARRIVE.png', urgentIcon: '/common/arrows/ARRIVE.png', label: 'TIBA', color: '#22C55E' },
  IDLE: { icon: '/common/arrows/IDLE.png', urgentIcon: '/common/arrows/IDLE.png', label: 'SIAGA', color: '#71717A' }
}

const URGENT_DISTANCE_M = 120

export function isUrgentPayload(payload) {
  return Boolean(
    payload &&
    payload.status === 'navigating' &&
    typeof payload.distM === 'number' &&
    payload.distM <= URGENT_DISTANCE_M &&
    payload.turn !== 'STRAIGHT' &&
    payload.turn !== 'ARRIVE' &&
    payload.turn !== 'IDLE'
  )
}

export function resolveManeuver(code, urgent) {
  const entry = MANEUVER_MAP[code] || MANEUVER_MAP.IDLE
  return {
    icon: urgent ? entry.urgentIcon : entry.icon,
    label: entry.label,
    color: urgent ? '#EF4444' : entry.color
  }
}

export function buildVibeKey(payload) {
  if (!payload || payload.status !== 'navigating') return ''
  if (payload.turn === 'ARRIVE') return 'ARRIVE'
  return `${payload.turn}|${payload.road}|${payload.distMetersBucket}`
}

export function shouldVibrateTurn(prevKey, nextPayload) {
  if (!nextPayload || nextPayload.status !== 'navigating') return null
  if (nextPayload.turn === 'ARRIVE' && prevKey !== 'ARRIVE') return 'long'

  const nextKey = buildVibeKey(nextPayload)
  if (nextKey === prevKey) return null

  if (isUrgentPayload(nextPayload)) {
    return 'short'
  }
  return null
}

export function parsePayload(raw) {
  if (!raw) return null
  try {
    const data = typeof raw === 'string' ? JSON.parse(raw) : raw
    if (!data || typeof data !== 'object') return null
    const distM = typeof data.distM === 'number' && Number.isFinite(data.distM) ? Math.max(0, Math.round(data.distM)) : null
    // Kelompokkan jarak per 50 meter agar motor getar tidak menyala tiap perubahan 5-10 meter.
    const distMetersBucket = distM === null ? -1 : Math.floor(distM / 50)
    return {
      status: data.status === 'navigating' ? 'navigating' : 'idle',
      turn: typeof data.turn === 'string' && MANEUVER_MAP[data.turn] ? data.turn : 'IDLE',
      distText: typeof data.distText === 'string' && data.distText.trim() ? data.distText.trim() : '--',
      distM,
      distMetersBucket,
      road: typeof data.road === 'string' && data.road.trim() ? data.road.trim() : 'Menunggu Google Maps',
      eta: typeof data.eta === 'string' && data.eta.trim() ? data.eta.trim() : '--:--',
      remain: typeof data.remain === 'string' && data.remain.trim() ? data.remain.trim() : '--'
    }
  } catch (err) {
    return null
  }
}
