import request from './request'

export function getStock(productId) {
  return request({
    url: `/inventory/${productId}`,
    method: 'get'
  })
}

export function getInventoryPage(params) {
  return request({
    url: '/inventory/page',
    method: 'get',
    params
  })
}

export function updateInventory(productId, data) {
  return request({
    url: `/inventory/${productId}`,
    method: 'put',
    data
  })
}

export function preloadToRedis(productId) {
  return request({
    url: `/inventory/${productId}/preload`,
    method: 'post'
  })
}
