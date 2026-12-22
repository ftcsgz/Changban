import request from './request'

const root = '/family/inbox'
const options = { skipLoading: true, skipErrorMessage: true }
export const listInbox = (params) => request.get(root, { ...options, params })
export const countInbox = () => request.get(root + '/unread-count', options)
export const readInbox = (id) => request.put(root + '/' + id + '/read', null, options)
export const readAllInbox = (throughId) =>
  request.put(root + '/read-all', null, { ...options, params: { throughId } })
export const inboxEvents = ['checkin', 'message', 'help', 'reminder', 'binding', 'inbox', 'sync']
