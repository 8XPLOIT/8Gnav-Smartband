import test from 'node:test'
import assert from 'node:assert/strict'
import {
  parsePayload,
  resolveManeuver,
  isUrgentPayload,
  shouldVibrateTurn,
  buildVibeKey
} from '../src/common/navParser.js'

test('parsePayload parses valid JSON and buckets distance by 50m', () => {
  const raw = JSON.stringify({
    status: 'navigating',
    turn: 'LEFT',
    distText: '90 m',
    distM: 90,
    road: 'Jl. Raya Praya',
    eta: '14:35',
    remain: '3,2 km'
  })
  const parsed = parsePayload(raw)
  assert.equal(parsed.status, 'navigating')
  assert.equal(parsed.turn, 'LEFT')
  assert.equal(parsed.distMetersBucket, 1)
  assert.equal(isUrgentPayload(parsed), true)
})

test('parsePayload rejects malformed JSON and normalizes unknown turns', () => {
  assert.equal(parsePayload('{bad json'), null)
  const parsed = parsePayload({ status: 'navigating', turn: 'FLY_UP', distM: -10 })
  assert.equal(parsed.turn, 'IDLE')
  assert.equal(parsed.distM, 0)
  assert.equal(isUrgentPayload(parsed), false)
})

test('resolveManeuver switches to red arrow when urgent', () => {
  const normal = resolveManeuver('RIGHT', false)
  const urgent = resolveManeuver('RIGHT', true)
  assert.equal(normal.icon, '/common/arrows/RIGHT.png')
  assert.equal(urgent.icon, '/common/arrows/RIGHT_RED.png')
  assert.equal(urgent.color, '#EF4444')
})

test('shouldVibrateTurn debounces repeated turn bucket and triggers long on arrive', () => {
  const turn = parsePayload({
    status: 'navigating',
    turn: 'LEFT',
    distText: '110 m',
    distM: 110,
    road: 'Jl. Gajah Mada'
  })
  assert.equal(shouldVibrateTurn('', turn), 'short')
  assert.equal(shouldVibrateTurn(buildVibeKey(turn), turn), null)

  const arrive = parsePayload({ status: 'navigating', turn: 'ARRIVE', distText: '0 m', distM: 0 })
  assert.equal(shouldVibrateTurn(buildVibeKey(turn), arrive), 'long')
  assert.equal(shouldVibrateTurn('ARRIVE', arrive), null)
})
