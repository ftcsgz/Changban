/**
 * 健康趋势图请求参数：自选日期区间优先，否则使用周/月快捷范围。
 * @param {string} type
 * @param {'week'|'month'} range
 * @param {[string, string]|null|undefined} dateRange YYYY-MM-DD
 */
export function buildHealthRecordsQuery(type, range, dateRange) {
  const params = { type }
  if (Array.isArray(dateRange) && dateRange.length === 2 && dateRange[0] && dateRange[1]) {
    params.startDate = dateRange[0]
    params.endDate = dateRange[1]
  } else {
    params.range = range
  }
  return params
}
