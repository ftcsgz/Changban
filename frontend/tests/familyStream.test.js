import test from 'node:test'
import assert from 'node:assert/strict'
import { familyDecoder } from '../src/utils/familyStream.js'

const encode = (value) => new TextEncoder().encode(value)
test('实时通道按空行分帧，支持 UTF-8、分包和注释心跳', () => {
  const events = []
  const feed = familyDecoder((e) => events.push(e))
  const data =
    ':心跳\r\n\r\ndata:{"type":"ready"}\r\n\r\nevent:change\ndata: {"type":"message",\ndata: "elderId":12,"action":"示例"}\n'
  for (const byte of encode(data)) feed(new Uint8Array([byte]))
  assert.deepEqual(events, [{ type: 'ready' }])
  feed(encode('\n'))
  assert.equal(events[1].action, '示例')
})
test('同一网络包的多条变化都交给订阅者，不接受未知或缺少归属的事件', () => {
  const types = []
  const feed = familyDecoder((e) => types.push(e.type))
  feed(
    encode(
      ['checkin', 'help', 'reminder', 'binding', 'message', 'unknown']
        .map((type) => 'data:' + JSON.stringify({ type, elderId: 8 }) + '\n\n')
        .join('') + 'data:{"type":"help"}\n\n'
    )
  )
  assert.deepEqual(types, ['checkin', 'help', 'reminder', 'binding', 'message'])
})
test('截断或异常的帧不应被当成业务变化', () => {
  const feed = familyDecoder(() => assert.fail('不应分发'))
  feed(encode('data:{'))
  assert.throws(() => feed(encode('\n\n')))
  assert.throws(() => familyDecoder(() => {})(encode('x'.repeat(17000))))
})
