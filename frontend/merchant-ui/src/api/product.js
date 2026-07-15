import request from './request'

export function getProductPage(params) {
  return request({
    url: '/products/page',
    method: 'get',
    params
  })
}

export function getProductById(id) {
  return request({
    url: `/products/${id}`,
    method: 'get'
  })
}

export function createProduct(data) {
  return request({
    url: '/products',
    method: 'post',
    data
  })
}

export function updateProduct(id, data) {
  return request({
    url: `/products/${id}`,
    method: 'put',
    data
  })
}

export function deleteProduct(id) {
  return request({
    url: `/products/${id}`,
    method: 'delete'
  })
}

export function enableProduct(id) {
  return request({
    url: `/products/${id}/enable`,
    method: 'put'
  })
}

export function disableProduct(id) {
  return request({
    url: `/products/${id}/disable`,
    method: 'put'
  })
}
