import request from './request'

export function getUserById(id) {
  return request({
    url: `/users/${id}`,
    method: 'get'
  })
}

export function getUserPage(params) {
  return request({
    url: '/users/page',
    method: 'get',
    params
  })
}

export function updateUser(id, data) {
  return request({
    url: `/users/${id}`,
    method: 'put',
    data
  })
}

export function disableUser(id) {
  return request({
    url: `/users/${id}/disable`,
    method: 'put'
  })
}

export function updateUserStatus(id, status) {
  // status: 'ACTIVE' → enable, 'INACTIVE' → disable
  const endpoint = status === 'ACTIVE' ? 'enable' : 'disable'
  return request({
    url: `/users/${id}/${endpoint}`,
    method: 'put'
  })
}
