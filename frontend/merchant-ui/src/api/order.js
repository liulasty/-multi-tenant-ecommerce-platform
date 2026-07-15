import request from './request'

export function getOrderPage(params) {
  return request({
    url: '/orders/page',
    method: 'get',
    params
  })
}

export function getOrderByOrderNo(orderNo) {
  return request({
    url: `/orders/no/${orderNo}`,
    method: 'get'
  })
}

export function updateOrderStatus(orderNo, newStatus) {
  return request({
    url: `/orders/${orderNo}/status`,
    method: 'put',
    data: { newStatus }
  })
}

export function cancelOrder(orderNo) {
  return request({
    url: `/orders/${orderNo}/cancel`,
    method: 'post'
  })
}

export function payOrder(orderNo) {
  return request({
    url: `/orders/${orderNo}/pay`,
    method: 'post'
  })
}

export function createOrder(data) {
  return request({
    url: '/orders',
    method: 'post',
    data
  })
}
