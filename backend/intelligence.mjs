// Ambient Relevance Engine — 100% deterministic scoring with optional Workers AI wording hook.
// Never requires external API keys; never leaks personal lane data to the partner.

const DAY_MS = 86400000
const sum = xs => xs.reduce((a, b) => a + b, 0)
const addDays = (iso, n) => new Date(Date.parse(iso + 'T00:00:00Z') + n * DAY_MS).toISOString().slice(0, 10)
const dayDiff = (from, to) => Math.round((Date.parse(to + 'T00:00:00Z') - Date.parse(from + 'T00:00:00Z')) / DAY_MS)

const DOMAIN_TARGET = {
  time: 20, household: 21, health: 22, career: 23, shopping: 24,
  relationship: 25, goals: 26, vault: 27, lifestyle: 28, automation: 29, knowledge: 31
}

function stableId(seed) {
  let h = 2166136261
  for (let i = 0; i < seed.length; i++) {
    h ^= seed.charCodeAt(i)
    h = Math.imul(h, 16777619)
  }
  return 'sa_' + (h >>> 0).toString(16).padStart(8, '0')
}

export function isQuietHourVN(nowMs = Date.now(), startHour = 22, endHour = 7) {
  const vnHour = new Date(nowMs + 7 * 3600000).getUTCHours()
  if (startHour === endHour) return false
  return startHour < endHour ? (vnHour >= startHour && vnHour < endHour) : (vnHour >= startHour || vnHour < endHour)
}

/**
 * Score an alert candidate: impact(1-5) * urgency(1-5) * novelty(1-4) * quietFactor(0.45|1)
 * Maximum raw score is 100.
 */
function scoreCandidate({ impact = 2, urgency = 2, novelty = 2, quiet = false, severity = 'INFO' }) {
  const quietFactor = (quiet && severity !== 'CRITICAL') ? 0.45 : 1.0
  return Math.max(1, Math.min(100, Math.round(impact * urgency * novelty * 5 * quietFactor)))
}

export function evaluateRelevance(snapshot, ackMap = new Map(), nowMs = Date.now()) {
  const today = snapshot.today
  const by = snapshot.by
  const quiet = isQuietHourVN(nowMs)
  const report = snapshot.reports?.at(-1) ?? null
  const isSunday = new Date(today + 'T00:00:00Z').getUTCDay() === 0
  const candidates = []

  function push({ fingerprint, domain, severity, impact, urgency, novelty = 2, title, body, target, scope = 'shared', action = {} }) {
    const existing = ackMap.get(fingerprint)
    if (existing) {
      if (existing.status === 'done' || existing.status === 'dismissed') return
      if (existing.status === 'snoozed' && existing.snooze_until && existing.snooze_until > nowMs) return
    }
    const id = stableId(fingerprint)
    const score = scoreCandidate({ impact, urgency, novelty, quiet, severity })
    candidates.push({
      id,
      fingerprint,
      domain,
      severity,
      score,
      priority: severity === 'CRITICAL' ? 3 : severity === 'WARNING' ? 2 : severity === 'NOTICE' ? 1 : 0,
      title,
      body,
      detail: body,
      target,
      scope,
      action_payload: action,
      status: existing?.status ?? 'open',
      created_at: nowMs
    })
  }

  // 1. Finance signals
  if (report) {
    if (report.free < 0) {
      push({
        fingerprint: `finance:gap:${report.cycleId}:${today}`,
        domain: 'finance',
        severity: 'CRITICAL',
        impact: 5, urgency: 5, novelty: 2,
        title: 'Quỹ chung đang thiếu',
        body: `Số dư sau dự trù: ${report.free.toLocaleString('vi-VN')} ₫. Xem lại hóa đơn và khoản chi linh hoạt.`,
        target: 3,
        action: { route: 'allocation' }
      })
    } else if (report.projected < 0) {
      const cut = Math.ceil(-report.projected / Math.max(1, report.remaining))
      push({
        fingerprint: `finance:pace:${report.cycleId}:${today}`,
        domain: 'finance',
        severity: 'WARNING',
        impact: 4, urgency: 4, novelty: 2,
        title: 'Tốc độ chi đang vượt nhịp kỳ lương',
        body: `Giảm chi linh hoạt khoảng ${cut.toLocaleString('vi-VN')} ₫/ngày để cuối kỳ không bị hụt.`,
        target: 8,
        action: { route: 'outlook' }
      })
    }
    if (report.remaining > 0 && report.safeToday === 0) {
      push({
        fingerprint: `finance:daily-zero:${today}`,
        domain: 'finance',
        severity: 'WARNING',
        impact: 3, urgency: 4, novelty: 2,
        title: 'Hạn mức chi hôm nay đã hết',
        body: 'Đối chiếu khoản đã ghi và cân nhắc hoãn chi chưa cấp thiết sang ngày mai.',
        target: 1,
        action: { route: 'ledger' }
      })
    }
    for (const a of (report.alerts ?? []).filter(x => ['due', 'budget', 'category_trend', 'reserve'].includes(x.code)).slice(0, 5)) {
      push({
        fingerprint: `finance:${a.code}:${a.message}:${today}`,
        domain: 'finance',
        severity: a.level === 'CRITICAL' ? 'CRITICAL' : a.level === 'WARNING' ? 'WARNING' : 'NOTICE',
        impact: a.code === 'due' ? 4 : 3,
        urgency: a.code === 'due' ? 4 : 2,
        novelty: 2,
        title: a.code === 'due' ? 'Khoản đến hạn trong kỳ' : a.code === 'reserve' ? 'Quỹ dự phòng cần bồi đắp' : 'Cảnh báo ngân sách',
        body: a.message,
        target: a.code === 'budget' ? 7 : 19,
        action: { route: 'reports' }
      })
    }
  }

  // Pending payday cycle
  if (snapshot.stage !== 'ACTIVE' && Object.keys(snapshot.pending ?? {}).length > 0) {
    const waiting = Object.keys(snapshot.pending).length === 1
    push({
      fingerprint: `finance:payday:${snapshot.stage}:${Object.keys(snapshot.pending).sort().join(',')}`,
      domain: 'finance',
      severity: 'WARNING',
      impact: 4, urgency: 3, novelty: 3,
      title: waiting ? 'Chờ người còn lại nhập lương' : 'Phương án chia lương sẵn sàng',
      body: waiting ? 'Một người đã lưu lương. Khi đủ cả hai, hệ thống sẽ tự đề xuất chia tiền.' : 'Vào Kế hoạch để cùng xem và duyệt kỳ lương mới.',
      target: 3,
      action: { route: 'allocation' }
    })
  }

  // Duplicate / recurring anomaly heuristic (last 14 days shared expenses)
  const sharedExpenses = (snapshot.shared?.rows ?? []).filter(r => r.kind === 'expense')
  const recentExpenses = sharedExpenses.filter(r => r.date >= addDays(today, -14))
  const byCat = new Map()
  for (const r of sharedExpenses.filter(r => r.date >= addDays(today, -90) && r.date < addDays(today, -14))) {
    const list = byCat.get(r.category) ?? []
    list.push(r.value)
    byCat.set(r.category, list)
  }
  for (const r of recentExpenses.slice(-20)) {
    const hist = byCat.get(r.category)
    if (hist && hist.length >= 4) {
      const sorted = [...hist].sort((a, b) => a - b)
      const median = sorted[Math.floor(sorted.length / 2)]
      if (median > 0 && r.value >= median * 2.5 && r.value - median >= 200000) {
        push({
          fingerprint: `finance:anomaly:${r.id}`,
          domain: 'finance',
          severity: 'NOTICE',
          impact: 3, urgency: 2, novelty: 3,
          title: `Chi bất thường · ${r.category}`,
          body: `${r.value.toLocaleString('vi-VN')} ₫ ngày ${r.date.slice(5)} cao hơn nhiều so với mức thường ngày (${median.toLocaleString('vi-VN')} ₫).`,
          target: 1,
          action: { route: 'ledger', id: r.id }
        })
      }
    }
  }

  // 2. Life, Health, Household, Career, Documents, Relationship signals
  const slots = new Map()
  for (const scope of ['shared', 'personal']) {
    for (const r of (snapshot[scope]?.records ?? [])) {
      if (r.done || r.deleted_at) continue

      if (r.kind === 'bill' && r.due) {
        const diff = dayDiff(today, r.due)
        if (diff <= 2) {
          push({
            fingerprint: `bill:${r.id}:${r.due}`,
            domain: 'finance',
            severity: diff <= 0 ? 'CRITICAL' : 'WARNING',
            impact: 4, urgency: diff <= 0 ? 5 : 4, novelty: 2,
            title: diff < 0 ? 'Hóa đơn quá hạn' : diff === 0 ? 'Hóa đơn đến hạn hôm nay' : 'Hóa đơn sắp đến hạn',
            body: `${r.name} · ${r.due}${r.value > 0 ? ` · ${r.value.toLocaleString('vi-VN')} ₫` : ''}`,
            target: 14, scope,
            action: { route: 'assets', kind: 'bill', id: r.id }
          })
        }
        continue
      }

      if (r.kind !== 'life') continue
      if (r.assignee !== 'both' && r.assignee !== 'private' && r.assignee !== by) continue

      // Automation rules
      if (r.domain === 'automation') {
        if (r.rule === 'daily-budget' && report) {
          push({
            fingerprint: `auto:daily:${r.id}:${today}`,
            domain: 'automation', severity: 'INFO', impact: 2, urgency: 2, novelty: 1,
            title: 'Hạn mức hôm nay',
            body: `${report.safeToday.toLocaleString('vi-VN')} ₫ khả dụng theo sổ hôm nay.`,
            target: 8, scope
          })
        }
        if (r.rule === 'weekly-review' && isSunday) {
          push({
            fingerprint: `auto:weekly:${r.id}:${today}`,
            domain: 'automation', severity: 'NOTICE', impact: 3, urgency: 3, novelty: 3,
            title: 'Tổng kết tuần gia đình',
            body: 'Cùng nhìn lại thu chi, việc nhà đã xong và kế hoạch tuần tới.',
            target: 7, scope
          })
        }
      }

      // Document / Vault expiry (30d / 7d window)
      if (r.domain === 'vault' && r.due) {
        const diff = dayDiff(today, r.due)
        if (diff <= 30) {
          push({
            fingerprint: `vault:expiry:${r.id}:${diff <= 7 ? '7d' : '30d'}`,
            domain: 'vault',
            severity: diff <= 0 ? 'CRITICAL' : diff <= 7 ? 'WARNING' : 'NOTICE',
            impact: 4, urgency: diff <= 7 ? 4 : 2, novelty: 3,
            title: diff < 0 ? 'Giấy tờ đã hết hạn' : diff <= 7 ? 'Giấy tờ sắp hết hạn (7 ngày)' : 'Giấy tờ sắp đến hạn gia hạn',
            body: `${r.name} · ${r.due}`,
            target: 27, scope,
            action: { route: 'life', domain: 'vault', id: r.id }
          })
        }
      }

      // Relationship anniversaries & dates
      if (r.domain === 'relationship' && r.due) {
        const diff = dayDiff(today, r.due)
        if (diff >= 0 && diff <= 7) {
          push({
            fingerprint: `us:event:${r.id}:${r.due}`,
            domain: 'relationship',
            severity: 'NOTICE',
            impact: 3, urgency: diff <= 1 ? 4 : 2, novelty: 3,
            title: diff === 0 ? 'Hôm nay có kế hoạch của hai bạn' : `Còn ${diff} ngày đến dịp đặc biệt`,
            body: `${r.name}${r.time ? ` · ${r.time}` : ''}`,
            target: 25, scope,
            action: { route: 'us', id: r.id }
          })
        }
      }

      // Habit / Health gentle nudge
      if (r.domain === 'health' && r.repeat === 'daily' && r.due && r.due <= today) {
        push({
          fingerprint: `health:habit:${r.id}:${today}`,
          domain: 'health',
          severity: 'NOTICE',
          impact: 2, urgency: 3, novelty: 2,
          title: 'Giữ nhịp thói quen sức khỏe',
          body: `${r.name}${r.time ? ` · ${r.time}` : ''}`,
          target: 22, scope,
          action: { route: 'life', domain: 'health', id: r.id }
        })
      }

      // Due soon / overdue reminders
      if (r.remind && r.due && r.due <= addDays(today, 3)) {
        const diff = dayDiff(today, r.due)
        push({
          fingerprint: `due:${r.id}:${r.due}`,
          domain: r.domain,
          severity: diff < 0 ? 'CRITICAL' : diff === 0 ? 'WARNING' : 'NOTICE',
          impact: r.domain === 'career' || r.domain === 'household' ? 3 : 2,
          urgency: diff < 0 ? 5 : diff === 0 ? 4 : 2,
          novelty: 2,
          title: diff < 0 ? 'Việc quá hạn' : diff === 0 ? 'Việc hôm nay' : 'Việc sắp đến',
          body: `${r.name} · ${r.due}${r.time ? ` ${r.time}` : ''}`,
          target: DOMAIN_TARGET[r.domain] ?? 20,
          scope,
          action: { route: 'life', domain: r.domain, id: r.id }
        })
      }

      // Time conflict detection
      if (r.domain === 'time' && r.due && r.time && r.due >= today) {
        const slotKey = `${r.due} ${r.time}`
        if (slots.has(slotKey)) {
          push({
            fingerprint: `time:conflict:${slotKey}`,
            domain: 'time',
            severity: 'WARNING',
            impact: 4, urgency: 4, novelty: 3,
            title: 'Lịch trùng giờ',
            body: `${slotKey} · kiểm tra lịch "${slots.get(slotKey)}" và "${r.name}".`,
            target: 20, scope,
            action: { route: 'life', domain: 'time' }
          })
        } else {
          slots.set(slotKey, r.name)
        }
      }
    }
  }

  // Shopping vs available cash
  const shopping = (snapshot.shared?.records ?? []).filter(r => !r.done && !r.deleted_at && (r.kind === 'shopping' || (r.kind === 'life' && r.domain === 'shopping')))
  const shoppingTotal = sum(shopping.map(r => r.value))
  if (report && shoppingTotal > Math.max(0, report.free)) {
    push({
      fingerprint: `shopping:over:${today}`,
      domain: 'shopping',
      severity: 'WARNING',
      impact: 3, urgency: 3, novelty: 2,
      title: 'Danh sách mua vượt tiền khả dụng',
      body: `Dự kiến ${shoppingTotal.toLocaleString('vi-VN')} ₫ — xem lại món có thể hoãn.`,
      target: 24,
      action: { route: 'life', domain: 'shopping' }
    })
  }

  // Weekly Sunday recap fallback
  if (isSunday && !candidates.some(c => c.fingerprint.startsWith('auto:weekly:'))) {
    push({
      fingerprint: `system:weekly-recap:${today}`,
      domain: 'finance',
      severity: 'INFO',
      impact: 2, urgency: 2, novelty: 3,
      title: 'Tổng kết tuần cùng nhau',
      body: 'Dành 3 phút tối Chủ nhật xem lại thu chi và sắp xếp việc tuần mới.',
      target: 7,
      action: { route: 'reports' }
    })
  }

  // Dedupe by fingerprint keeping highest score
  const unique = new Map()
  for (const c of candidates) {
    const prev = unique.get(c.fingerprint)
    if (!prev || c.score > prev.score) unique.set(c.fingerprint, c)
  }

  return [...unique.values()]
    .sort((a, b) => b.score - a.score || b.priority - a.priority)
    .slice(0, 40)
}

/**
 * Optional Workers AI phrasing adapter — safely falls back to deterministic copy if env.AI is missing or fails.
 */
export async function enhanceWithAI(env, alerts) {
  if (!env?.AI || !alerts.length) return alerts
  try {
    const top = alerts.slice(0, 3)
    const prompt = 'Viết lại ngắn gọn, tự nhiên, lịch sự bằng tiếng Việt (tối đa 16 từ mỗi dòng, giữ nguyên số tiền/ngày) cho các nhắc nhở sau:\n' +
      top.map((a, i) => `${i + 1}. ${a.title}: ${a.body}`).join('\n')
    const out = await env.AI.run('@cf/meta/llama-3.1-8b-instruct', { prompt })
    const lines = String(out?.response ?? '').split('\n').map(l => l.replace(/^\d+[.)]\s*/, '').trim()).filter(Boolean)
    return alerts.map((a, i) => (i < 3 && lines[i]) ? { ...a, body: lines[i], aiEnhanced: true } : a)
  } catch {
    return alerts
  }
}

export function computeCoupleFairness(snapshot) {
  const activeCycle = snapshot.cycles?.at(-1)
  const financeContrib = activeCycle?.plan?.contribution ?? { A: 0, B: 0 }
  const sharedLife = (snapshot.shared?.records ?? []).filter(r => r.kind === 'life' && !r.deleted_at)
  const chores = sharedLife.filter(r => r.domain === 'household')
  const doneA = chores.filter(r => r.done && (r.assignee === 'A' || (r.assignee === 'both' && r.by === 'A'))).length
  const doneB = chores.filter(r => r.done && (r.assignee === 'B' || (r.assignee === 'both' && r.by === 'B'))).length
  const totalContrib = (financeContrib.A ?? 0) + (financeContrib.B ?? 0)
  return {
    contribution: {
      A: financeContrib.A ?? 0,
      B: financeContrib.B ?? 0,
      shareABps: totalContrib > 0 ? Math.round((financeContrib.A ?? 0) * 10000 / totalContrib) : 5000
    },
    choresDone: { A: doneA, B: doneB, open: chores.filter(r => !r.done).length }
  }
}
