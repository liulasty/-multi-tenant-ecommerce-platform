import request from './request'

export function getConfig(tenantId) {
  return request.get(`/admin/datasource/${tenantId}`)
}

export function updateConfig(tenantId, data) {
  return request.put(`/admin/datasource/${tenantId}`, data)
}

export function validateConnection(tenantId) {
  return request.post(`/admin/datasource/${tenantId}/validate`)
}
