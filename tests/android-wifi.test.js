import test from 'node:test'
import assert from 'node:assert/strict'
import { findWirelessDevice } from '../scripts/android-wifi.mjs'

const other = 'List of devices attached\r\nemulator-5554\tdevice\r\nUSB123\tdevice\r\n'
const paired = 'adb-phone-a1b2._adb-tls-connect._tcp'

test('无线调试优先使用已配对的无线连接，忽略 USB 和模拟器', () => {
  assert.equal(findWirelessDevice(other + paired + '\tdevice\r\n'), paired)
  assert.equal(findWirelessDevice(other + '192.168.1.8:32100  device'), '192.168.1.8:32100')
})

test('没有在线无线设备或有多个连接时禁止自动选择', () => {
  assert.throws(() => findWirelessDevice(other + paired + '\toffline\n192.168.1.8:32100 unauthorized'), /没有在线/)
  assert.throws(() => findWirelessDevice(paired + '\tdevice\n192.168.1.8:32100 device'), /多个无线/)
})
