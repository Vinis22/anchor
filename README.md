# Anchor — Transactional Outbox Pattern (PostgreSQL + Kafka)

![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Stack](https://img.shields.io/badge/Stack-Java%20%7C%20Spring%20Boot%20%7C%20PostgreSQL%20%7C%20Kafka%20%7C%20Vue%203-0f172a)

**Anchor** é uma implementação de referência do padrão **Transactional Outbox** integrando **PostgreSQL** e **Apache Kafka** para garantir **consistência eventual confiável e zero perda de eventos** em arquiteturas distribuídas — eliminando o problema clássico de *dual-write* entre banco de dados e broker de mensageria.

---

## Principais Funcionalidades

- **Atomicidade Banco + Evento:** A entidade de negócio e o evento de domínio são persistidos na mesma transação ACID no PostgreSQL.
- **Relay Resiliente para Kafka:** Publicação assíncrona com garantia *at-least-once* e controle de estado (`PENDING` → `PUBLISHED` / `FAILED`).
- **Tolerância a Falhas:** Recuperação automática caso o broker fique temporariamente indisponível, sem perda de mensagens.
- **Monitor de Outbox (Vue 3 + TypeScript):** Visualização didática da fila de eventos, status de entrega e simulação de falhas.

---

## Arquitetura

```text
HTTP Request ──► Service (@Transactional)
                     ├── INSERT business_entity
                     └── INSERT outbox_events (PENDING)
                              │
                              ▼
                  Outbox Relay Worker ──► Apache Kafka Topic
                              │
                              ▼
                  UPDATE outbox_events (PUBLISHED)
```

---

## Como Executar

```bash
git clone https://github.com/Vinis22/anchor.git
cd anchor
docker compose up --build
```

Após subir os containers, acesse o painel web na porta configurada no `docker-compose.yml`.

---

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE) para mais informações.
