import request from './request'

export function getConnectionPool(tenantId) {
  return request.get(`/admin/monitor/${tenantId}/connection-pool`)
}

export function getMetrics(tenantId, params) {
  return request.get(`/admin/monitor/${tenantId}/metrics`, { params })
}
