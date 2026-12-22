import request from './request'

// 请求用申请 ID，解除已建立的关系用对方的用户 ID。
export const getOutgoingRequests = (config) => request.get('/family/bind/outgoing', config)
export const withdrawBindRequest = (requestId, config) =>
  request.delete(`/family/bind/request/${requestId}`, config)
export const unbindMember = (memberId, config) =>
  request.delete(`/family/bind/member/${memberId}`, config)
