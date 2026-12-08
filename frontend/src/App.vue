<script setup lang="ts">
import { ref, onMounted } from 'vue'

interface OutboxEvent {
  id: number
  idempotencyKey: string
  status: string
  attempts: number
  createdAt: string
}

const totalOrders = ref(0)
const pendingOutbox = ref(0)
const deliveredKafka = ref(0)
const lostEvents = ref(0)
const kafkaOutage = ref(false)
const loading = ref(false)
const events = ref<OutboxEvent[]>([])

async function fetchMetrics() {
  try {
    const res = await fetch('/api/v1/metrics')
    if (!res.ok) return
    const data = await res.json()
    totalOrders.value = data.totalOrders ?? 0
    pendingOutbox.value = data.pendingOutbox ?? 0
    deliveredKafka.value = data.deliveredKafka ?? 0
    lostEvents.value = data.lostEvents ?? 0
    if (Array.isArray(data.events)) {
      events.value = data.events
    }
  } catch {
    // Keep current state
  }
}

async function triggerBurst() {
  loading.value = true
  try {
    await fetch('/api/v1/orders/burst', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ count: 50, simulateOutage: kafkaOutage.value }),
    })
    await fetchMetrics()
  } catch {
    // Ignore transient error
  } finally {
    loading.value = false
  }
}

onMounted(fetchMetrics)
</script>

<template>
  <div class="swiss-page">
    <header class="swiss-header">
      <div>
        <span class="doc-id">TRANSACTIONAL OUTBOX &amp; KAFKA RELAY</span>
        <h1>ANCHOR</h1>
        <p class="hero-sub">
          Garante <strong>zero perda de eventos</strong> entre o PostgreSQL e o Kafka. Mesmo se o Kafka cair, os pedidos ficam salvos na tabela Outbox e são entregues assim que o broker voltar.
        </p>
      </div>
      <div class="zero-loss-box">
        <span class="zl-label">EVENTOS PERDIDOS</span>
        <span class="zl-num">{{ lostEvents }}</span>
      </div>
    </header>

    <main class="grid-frame">
      <section class="guide-strip">
        <strong>Como testar a resiliência:</strong>
        <span>1. Marque <em>Simular Queda do Kafka</em> e clique em <em>Disparar 50 Pedidos</em> (eles ficam retidos no Outbox).</span>
        <span>2. Desmarque a queda e veja o Relay entregar todos ao Kafka sem perder nenhum.</span>
      </section>

      <section class="flow-board">
        <div class="flow-node">
          <div class="node-idx">PASSO 1 // TRANSAÇÃO ACID</div>
          <div class="node-title">Banco + Tabela Outbox</div>
          <div class="node-stat">{{ totalOrders }} pedidos &middot; {{ pendingOutbox }} pendentes</div>
        </div>
        <div class="flow-arrow">&rarr;</div>
        <div class="flow-node">
          <div class="node-idx">PASSO 2 // RELAY WORKER</div>
          <div class="node-title">Leitor com Retry</div>
          <div class="node-stat">{{ kafkaOutage ? 'AGUARDANDO KAFKA' : 'ENTREGANDO' }}</div>
        </div>
        <div class="flow-arrow">&rarr;</div>
        <div class="flow-node" :class="{ outage: kafkaOutage }">
          <div class="node-idx">PASSO 3 // KAFKA</div>
          <div class="node-title">{{ kafkaOutage ? 'KAFKA FORA DO AR' : 'Tópico: orders.created' }}</div>
          <div class="node-stat">{{ deliveredKafka }} entregues</div>
        </div>
      </section>

      <section class="chaos-bar">
        <div class="chaos-left">
          <span class="chaos-tag">TESTE DE CAOS</span>
          <label class="swiss-check">
            <input v-model="kafkaOutage" type="checkbox" />
            <span>Simular Queda do Kafka</span>
          </label>
        </div>
        <button type="button" class="btn-solid" :disabled="loading" @click="triggerBurst">
          {{ loading ? 'DISPARANDO...' : 'DISPARAR 50 PEDIDOS' }}
        </button>
      </section>

      <section class="ledger-box">
        <div class="ledger-head">
          <span>REGISTRO DE EVENTOS OUTBOX</span>
          <span>{{ events.length }} REGISTROS</span>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>CHAVE DE IDEMPOTÊNCIA</th>
                <th>STATUS</th>
                <th class="num">TENTATIVAS</th>
                <th>CRIADO EM</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="events.length === 0">
                <td colspan="5" class="empty-cell">
                  Nenhum evento ainda. Clique em "DISPARAR 50 PEDIDOS" acima para ver o Outbox em ação.
                </td>
              </tr>
              <tr v-for="ev in events" :key="ev.id">
                <td class="mono">#{{ ev.id }}</td>
                <td class="mono">{{ ev.idempotencyKey }}</td>
                <td>
                  <span class="status-mark" :class="ev.status === 'DELIVERED' ? 'ok' : 'warn'">
                    {{ ev.status }}
                  </span>
                </td>
                <td class="num mono">{{ ev.attempts }}</td>
                <td class="mono">{{ ev.createdAt }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </main>
  </div>
</template>

<style scoped>
.swiss-page {
  min-height: 100vh;
  background: #f4f2ed;
  color: #111111;
  font-family: 'Helvetica Neue', 'Arial', sans-serif;
}
.swiss-header {
  max-width: 1160px;
  margin: 0 auto;
  padding: 24px 32px;
  border-bottom: 2px solid #111111;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}
.doc-id {
  display: block;
  font-family: 'JetBrains Mono', monospace;
  font-size: 11px;
  letter-spacing: 0.08em;
  margin-bottom: 4px;
}
.swiss-header h1 {
  margin: 0 0 8px;
  font-size: 38px;
  font-weight: 800;
  letter-spacing: -0.04em;
  line-height: 0.9;
}
.hero-sub {
  margin: 0;
  font-size: 14px;
  color: #333333;
  max-width: 600px;
}
.zero-loss-box {
  border: 2px solid #111111;
  background: #ffffff;
  padding: 10px 18px;
  text-align: right;
  min-width: 150px;
}
.zl-label {
  display: block;
  font-family: 'JetBrains Mono', monospace;
  font-size: 10px;
  letter-spacing: 0.08em;
}
.zl-num {
  font-size: 32px;
  font-weight: 800;
}
.grid-frame {
  max-width: 1160px;
  margin: 0 auto;
  padding: 22px 32px 48px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.guide-strip {
  border: 1px solid #111111;
  background: #ffffff;
  padding: 12px 16px;
  font-size: 13px;
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
}
.flow-board {
  display: grid;
  grid-template-columns: 1fr auto 1fr auto 1fr;
  align-items: center;
  gap: 12px;
  border: 1px solid #111111;
  background: #ffffff;
  padding: 18px;
}
.flow-node {
  border: 1px solid #111111;
  padding: 14px;
  background: #faf9f6;
}
.flow-node.outage {
  background: #fdf2f2;
  border-color: #d92b2b;
}
.node-idx {
  font-family: 'JetBrains Mono', monospace;
  font-size: 10px;
  color: #555555;
  margin-bottom: 6px;
}
.node-title {
  font-size: 15px;
  font-weight: 700;
  margin-bottom: 6px;
}
.node-stat {
  font-family: 'JetBrains Mono', monospace;
  font-size: 12px;
}
.flow-arrow {
  font-size: 20px;
  font-weight: 700;
}
.chaos-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border: 1px solid #111111;
  background: #ffffff;
}
.chaos-left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.chaos-tag {
  font-family: 'JetBrains Mono', monospace;
  font-size: 10px;
  font-weight: 700;
  padding: 3px 7px;
  background: #d92b2b;
  color: #ffffff;
}
.swiss-check {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.btn-solid {
  padding: 10px 20px;
  border: 1px solid #111111;
  background: #111111;
  color: #ffffff;
  font-family: 'JetBrains Mono', monospace;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.ledger-box {
  border: 1px solid #111111;
  background: #ffffff;
}
.ledger-head {
  display: flex;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #111111;
  font-family: 'JetBrains Mono', monospace;
  font-size: 11px;
  font-weight: 700;
  background: #ebe8e1;
}
.table-wrap {
  overflow-x: auto;
}
table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
th {
  text-align: left;
  padding: 10px 14px;
  font-family: 'JetBrains Mono', monospace;
  font-size: 11px;
  border-bottom: 1px solid #111111;
}
td {
  padding: 11px 14px;
  border-bottom: 1px solid #e2dfd7;
}
.num {
  text-align: right;
}
.mono {
  font-family: 'JetBrains Mono', monospace;
}
.empty-cell {
  text-align: center;
  padding: 26px;
  font-size: 13px;
  color: #555555;
}
.status-mark.ok {
  font-weight: 700;
}
.status-mark.warn {
  color: #d92b2b;
  font-weight: 700;
}
@media (max-width: 850px) {
  .swiss-header,
  .flow-board,
  .chaos-bar {
    grid-template-columns: 1fr;
    flex-direction: column;
    align-items: stretch;
  }
  .flow-arrow {
    display: none;
  }
}
</style>
