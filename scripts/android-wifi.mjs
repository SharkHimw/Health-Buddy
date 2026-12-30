// Paired devices appear under an mDNS service name or an explicit adb connect address.
export function findWirelessDevice(list) {
  const devices = []
  for (const line of list.split(/\r?\n/)) {
    const [serial, state] = line.trim().split(/\s+/)
    if (state !== 'device') continue
    if (/_adb-tls-connect\._tcp\.?$/.test(serial) || /^(?:[\d.]+|\[[\da-f:%]+\]):\d+$/i.test(serial)) {
      devices.push(serial)
    }
  }
  if (!devices.length) throw new Error('没有在线的无线设备。请在同一 Wi-Fi 下开启无线调试并在 Android Studio 配对。')
  if (devices.length !== 1) throw new Error('有多个无线连接，请只保留要调试的手机的一条连接。')
  return devices[0]
}
