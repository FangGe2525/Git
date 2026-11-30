/**
 * 订阅站内通知的 SSE 流。
 * EventSource 不能带请求头，token 通过查询参数传给后端（后端只对 /sse/ 路径放行该方式）。
 */
export function subscribeNotifications(
  token: string | null | undefined,
  onNotify: (payload: any) => void
): () => void {
  if (!token || typeof EventSource === 'undefined') {
    return () => {}
  }
  const es = new EventSource(`/sse/notifications?token=${encodeURIComponent(token)}`)
  es.addEventListener('notification', (event) => {
    try {
      onNotify(JSON.parse((event as MessageEvent).data))
    } catch {
      // 忽略无法解析的推送
    }
  })
  return () => es.close()
}
