import { onMounted, onUnmounted } from 'vue'

// Android 的返回手势不会触发网页的 Escape。按打开顺序处理顶层，避免关掉底下的编辑页。
export function useSystemBack(backFromPage) {
  const layers = new Set()
  function track(event) {
    const node = event.target
    if (!node.matches('dialog, [popover]')) return
    layers.delete(node)
    if (event.newState === 'open') layers.add(node)
  }

  function topLayer() {
    const selector = 'showPopover' in HTMLElement.prototype ? 'dialog[open], :popover-open' : 'dialog[open]'
    for (const node of [...layers].reverse()) {
      if (node.isConnected && node.matches(selector)) return node
      layers.delete(node)
    }
    // 较早的 WebView 在 dialog 打开时没有 beforetoggle。
    return document.activeElement?.closest(selector) ?? document.querySelector(selector)
  }

  function systemBack(event) {
    const top = topLayer()
    if (!top) {
      if (backFromPage()) event.preventDefault()
      return
    }
    event.preventDefault()
    if (top.hasAttribute('popover')) top.hidePopover()
    else if (top.requestClose) top.requestClose()
    else if (top.dispatchEvent(new Event('cancel', { cancelable: true }))) top.close()
  }

  function keydown(event) {
    if (event.key !== 'Escape' || event.defaultPrevented || topLayer()) return
    if (backFromPage()) event.preventDefault()
  }

  onMounted(() => {
    document.addEventListener('beforetoggle', track, true)
    window.addEventListener('buddy-back', systemBack)
    window.addEventListener('keydown', keydown)
  })
  onUnmounted(() => {
    document.removeEventListener('beforetoggle', track, true)
    window.removeEventListener('buddy-back', systemBack)
    window.removeEventListener('keydown', keydown)
    layers.clear()
  })
}
