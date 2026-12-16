// 由打开的页面在时段开始时发送系统通知，点按后回到应用。
self.addEventListener('notificationclick', event => {
  event.notification.close()
  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
    const app = windows.find(client => new URL(client.url).pathname === '/')
    if (app) return app.focus()
    return self.clients.openWindow('/')
  })())
})
