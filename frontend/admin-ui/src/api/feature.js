import request from './request'

export function getFlags(tenantId) {
  return request.get(`/admin/features/${tenantId}`)
}

export function updateFlag(tenantId, data) {
  return request.put(`/admin/features/${tenantId}`, data)
}

export function checkFlag(tenantId, featureKey) {
  return request.get(`/admin/features/${tenantId}/${featureKey}`)
}
