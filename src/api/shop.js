export function createShopApi(request) {
  function write(path, method, value) {
    return request(path, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(value),
    })
  }

  return {
    state: () => request('/api/shop'),
    setQuantity: (id, quantity) => write('/api/shop/cart/' + encodeURIComponent(id), 'PUT', { quantity }),
    quote: useCoins => request('/api/shop/quote?useCoins=' + useCoins),
    orders: () => request('/api/shop/orders'),
    createOrder: order => write('/api/shop/orders', 'POST', order),
    transition: (orderNo, action) => write('/api/shop/orders/' + encodeURIComponent(orderNo) + '/transition', 'POST', { action }),
  }
}
