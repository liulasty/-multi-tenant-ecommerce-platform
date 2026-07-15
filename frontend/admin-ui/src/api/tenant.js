import request from './request'

export function getTenants(params) {
  return request.get('/admin/tenants/page', { params })
}

export function getTenant(id) {
  const path = /^\d+$/.test(String(id)) ? `/admin/tenants/${id}` : `/admin/tenants/tenantId/${id}`
  return request.get(path)
}

export function createTenant(data) {
  return request.post('/admin/tenants', data)
}

export function updateTenant(id, data) {
  const path = /^\d+$/.test(String(id)) ? `/admin/tenants/${id}` : `/admin/tenants/tenantId/${id}`
  return request.put(path, data)
}

export function enableTenant(tenantId) {
  return request.put(`/admin/tenants/${tenantId}/enable`)
}

export function disableTenant(tenantId) {
  return request.put(`/admin/tenants/${tenantId}/disable`)
}

export function deleteTenant(tenantId) {
  return request.delete(`/admin/tenants/${tenantId}`)
}
