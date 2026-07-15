import request from './request'

export function getCartItems() {
  return request({
    url: '/cart/items',
    method: 'get'
  })
}

export function addToCart(data) {
  return request({
    url: '/cart/items',
    method: 'post',
    data
  })
}

export function updateCartItem(productId, data) {
  return request({
    url: `/cart/items/${productId}`,
    method: 'put',
    data
  })
}

export function removeCartItem(productId) {
  return request({
    url: `/cart/items/${productId}`,
    method: 'delete'
  })
}

export function toggleSelect(productId, selected = true) {
  return request({
    url: `/cart/items/${productId}/select`,
    method: 'put',
    params: { selected }
  })
}

export function selectAll(selected = true) {
  return request({
    url: '/cart/select-all',
    method: 'put',
    params: { selected }
  })
}

export function getSelectedItems() {
  return request({
    url: '/cart/items/selected',
    method: 'get'
  })
}

export function getCartSummary() {
  return request({
    url: '/cart/summary',
    method: 'get'
  })
}

export function clearCart() {
  return request({
    url: '/cart/clear',
    method: 'delete'
  })
}
