const $ = (id) => document.getElementById(id)
const won = (value) => `${value.toLocaleString("ko-KR")}원`
/** 빼는 금액. 0원이면 -를 붙이지 않고, 환급이라 음수면 +로 보여 줍니다. */
const minus = (value) => value === 0 ? "0원" : value > 0 ? `-${won(value)}` : `+${won(-value)}`
const time = (value) => new Date(value).toLocaleString("ko-KR", {
  timeZone: "Asia/Seoul", month: "numeric", day: "numeric", hour: "2-digit", minute: "2-digit", hour12: false,
})

const PAYMENT_STATES = {
  READY: ["승인 전", "wait"],
  APPROVED: ["승인", "ok"],
  DECLINED: ["거절", "bad"],
  PARTIAL_CANCELED: ["부분 취소", "wait"],
  CANCELED: ["전액 취소", "bad"],
}
const NOTICE_STATES = {
  PENDING: ["보내는 중", "wait"],
  SENT: ["전달됨", "ok"],
  FAILED: ["전달 실패", "bad"],
}
const NOTICE_TYPES = { PAYMENT_APPROVED: "승인 통보", PAYMENT_CANCELED: "취소 통보" }

let apiKey = sessionStorage.getItem("apiKey")
let merchant
let page = 0
let selectedTid

/** 화면 요소를 만듭니다. 글자는 항상 텍스트로 넣어, 상품명에 태그가 있어도 실행되지 않습니다. */
function el(tag, props = {}, ...children) {
  const node = Object.assign(document.createElement(tag), props)
  node.append(...children.filter((child) => child != null))
  return node
}

const state = ([text, className]) => el("span", { className: `state ${className}` }, text)
const line = (name, value) => el("div", {}, el("dt", {}, name), el("dd", {}, value))

async function api(path, body) {
  const response = await fetch(path, {
    method: body ? "POST" : "GET",
    headers: { "X-API-KEY": apiKey, ...(body && { "Content-Type": "application/json" }) },
    body: body && JSON.stringify(body),
  }).catch(() => { throw new Error("서버에 연결하지 못했습니다. 잠시 뒤 다시 시도해 주세요.") })
  const data = await response.json().catch(() => null)
  // 402는 카드 거절입니다. 거절된 결제도 전표로 보여 줍니다.
  if (!response.ok && response.status !== 402) {
    throw Object.assign(new Error(data?.message ?? "요청을 처리하지 못했습니다."), { status: response.status })
  }
  return data
}

// ---------- 들어가기 ----------

async function enter(key) {
  apiKey = key
  merchant = await api("v1/me")
  sessionStorage.setItem("apiKey", key)
  $("merchant-name").textContent = merchant.name
  $("terms").textContent =
    `수수료 ${merchant.feeRateBp / 100}%와 부가세를 빼고, 거래일에서 영업일 ${merchant.settleDays}일 뒤에 지급합니다.`
  $("login").hidden = true
  $("console").hidden = false
  $("logout").hidden = false
  await Promise.all([loadPayments(), loadUpcoming()])
}

function leave() {
  sessionStorage.removeItem("apiKey")
  location.reload()
}

async function tryEnter(getKey) {
  $("login-error").textContent = ""
  try {
    await enter(await getKey())
  } catch (error) {
    $("login-error").textContent = error.message
  }
}

// ---------- 결제 ----------

async function loadPayments(nextPage = 0) {
  page = nextPage
  const { payments, hasNext } = await api(`v1/payments?page=${page}`)
  const rows = payments.map(paymentRow)
  if (page === 0) $("payment-rows").replaceChildren(...rows)
  else $("payment-rows").append(...rows)
  $("payments-empty").hidden = $("payment-rows").children.length > 0
  $("more").hidden = !hasNext
}

function paymentRow(payment) {
  const row = el("tr", { className: payment.tid === selectedTid ? "selected" : "" },
    el("td", { className: "time" }, time(payment.createdAt)),
    el("td", {}, el("button", { type: "button" }, payment.productName)),
    el("td", { className: "num" }, won(payment.amount)),
    el("td", {}, state(PAYMENT_STATES[payment.status])))
  row.dataset.tid = payment.tid
  row.onclick = () => openSlip(payment.tid).catch(showSlipError)
  return row
}

async function openSlip(tid) {
  selectedTid = tid
  for (const row of $("payment-rows").children) row.classList.toggle("selected", row.dataset.tid === tid)
  await renderSlip()
  $("slip").classList.add("open")
  $("slip").focus({ preventScroll: true })
}

async function renderSlip(message = "") {
  const tid = selectedTid
  const [payment, notices] = await Promise.all([
    api(`v1/payments/${tid}`), api(`v1/payments/${tid}/notifications`)])
  if (tid !== selectedTid) return // 그사이 다른 결제를 눌렀습니다.

  const cancelable = payment.status === "APPROVED" || payment.status === "PARTIAL_CANCELED"
  $("slip").replaceChildren(
    el("button", { className: "close", onclick: () => $("slip").classList.remove("open") }, "목록으로"),
    el("h2", {}, payment.productName),
    el("p", { className: "amount" }, won(payment.amount)),
    el("dl", { className: "lines" },
      line("상태", state(PAYMENT_STATES[payment.status])),
      payment.declineReason && line("거절 이유", payment.declineReason),
      payment.approveNo && line("승인번호", payment.approveNo),
      line("주문번호", payment.orderNo),
      line("거래번호", payment.tid),
      payment.canceledAmount > 0 ? line("취소 금액", minus(payment.canceledAmount)) : null,
      payment.canceledAmount > 0 ? line("남은 금액", won(payment.remainingAmount)) : null),
    cancelable ? cancelForm(payment, message) : null,
    ...(payment.approveNo ? noticeSection(notices) : []))

  if (notices.some((notice) => notice.status === "PENDING" && !notice.lastError)) {
    setTimeout(() => tid === selectedTid && !document.activeElement?.closest("#slip form")
      && renderSlip().catch(showSlipError), 1500)
  }
}

function showSlipError(error) {
  $("slip").replaceChildren(el("p", { className: "empty error" }, error.message))
}

function cancelForm(payment, message) {
  // 취소 번호는 전표를 그릴 때 한 번만 정합니다. 버튼을 두 번 눌러도 같은 번호라서 한 번만 취소됩니다.
  const cancelId = `WEB-${crypto.randomUUID()}`
  const amount = el("input", {
    type: "number", min: 1, max: payment.remainingAmount, value: payment.remainingAmount, required: true, id: "cancel-amount",
  })
  const button = el("button", {}, "취소하기")
  const error = el("p", { className: "error", role: "alert" }, message)
  const form = el("form", {},
    el("label", { htmlFor: "cancel-amount" }, "취소할 금액(원)"),
    el("div", { className: "inline" }, amount, button), error)
  form.onsubmit = async (event) => {
    event.preventDefault()
    button.disabled = true
    try {
      await api(`v1/payments/${payment.tid}/cancels`,
        { cancelId, amount: Number(amount.value), reason: "관리 화면에서 취소" })
      button.blur()
      await Promise.all([renderSlip(), loadPayments(), loadUpcoming()])
    } catch (e) {
      error.textContent = e.message
      button.disabled = false
    }
  }
  return el("section", {}, el("h3", {}, "결제 취소"), form)
}

function noticeSection(notices) {
  const heading = el("h3", {}, "가맹점 결제통보")
  if (notices.length === 0) {
    return [heading, el("p", { className: "note" }, "통보받을 주소가 등록되지 않았을 때의 결제입니다.")]
  }
  return [heading, el("ul", { className: "notices" }, ...notices.map((notice) => {
    const detail = notice.status === "SENT"
      ? `${time(notice.sentAt)}, ${notice.attempts}번 만에 전달`
      : notice.lastError
        ? `${notice.attempts}번 실패 (${notice.lastError})${notice.nextAttemptAt ? `, ${time(notice.nextAttemptAt)}에 다시 보냄` : ""}`
        : "곧 보냅니다"
    const resend = notice.status === "PENDING" ? null : el("button", { type: "button" }, "다시 보내기")
    if (resend) resend.onclick = async () => {
      resend.disabled = true
      await api(`v1/notifications/${notice.eventId}/resend`, {}).then(() => renderSlip()).catch(showSlipError)
    }
    return el("li", {},
      el("div", { className: "row" }, el("span", {}, NOTICE_TYPES[notice.type]), state(NOTICE_STATES[notice.status])),
      el("p", { className: "note" }, detail), resend)
  }))]
}

// ---------- 정산 ----------

async function loadUpcoming() {
  const s = await api("v1/settlements/upcoming")
  const items = [
    ["결제", won(s.salesAmount)],
    ["취소", minus(s.cancelAmount)],
    ["수수료", minus(s.fee)],
    ["부가세", minus(s.vat)],
    s.carriedAmount < 0 && ["이월", won(s.carriedAmount)],
  ].filter(Boolean).map(([name, value]) => line(name, value))
  const total = s.amountToCarry < 0 ? line("다음 정산에서 차감", won(s.amountToCarry)) : line("받을 금액", won(s.payoutAmount))
  total.className = "total"
  $("upcoming").replaceChildren(total, ...items)
}

async function loadSettlements() {
  const day = (offset) => new Date(Date.now() + offset * 86400000).toLocaleDateString("sv-SE", { timeZone: "Asia/Seoul" })
  const list = await api(`v1/settlements?from=${day(-90)}&to=${day(0)}`)
  $("settlement-rows").replaceChildren(...list.map((s) => el("tr", {},
    el("td", {}, s.baseDate),
    el("td", { className: "num" }, won(s.salesAmount)),
    el("td", { className: "num" }, minus(s.cancelAmount)),
    el("td", { className: "num" }, minus(s.fee + s.vat)),
    el("td", { className: "num" }, won(s.carriedAmount)),
    el("td", { className: "num state" }, won(s.payoutAmount)),
    el("td", {}, s.payDate ?? "다음 정산으로 이월"))))
  $("settlements-empty").hidden = list.length > 0
}

function showTab(name) {
  document.querySelector(".board").classList.toggle("wide", name === "settlements")
  for (const tab of ["payments", "settlements"]) {
    $(tab).hidden = tab !== name
    $(`tab-${tab}`).setAttribute("aria-selected", tab === name)
  }
}

// ---------- 버튼 연결 ----------

$("demo").onclick = () => tryEnter(async () => {
  const { apiKey: key } = await (await fetch("demo")).json()
  if (!key) throw new Error("체험용 가맹점이 준비되지 않았습니다.")
  return key
})
$("login-form").onsubmit = (event) => {
  event.preventDefault()
  tryEnter(async () => $("api-key").value.trim())
}
$("logout").onclick = leave
$("more").onclick = () => loadPayments(page + 1).catch(showSlipError)
$("tab-payments").onclick = () => { showTab("payments"); loadPayments().catch(showSlipError) }
$("tab-settlements").onclick = () => { showTab("settlements"); loadSettlements().catch(showSlipError) }

let orderNo
$("open-pay").onclick = () => {
  // 주문번호도 창을 열 때 한 번만 정합니다. 결제 버튼을 두 번 눌러도 한 번만 결제됩니다.
  orderNo = `WEB-${Date.now()}`
  $("pay-error").textContent = ""
  $("pay-dialog").showModal()
}
$("close-pay").onclick = () => $("pay-dialog").close()
$("pay-form").onsubmit = async (event) => {
  event.preventDefault()
  const button = event.submitter ?? $("pay-form").querySelector(".primary")
  button.disabled = true
  try {
    const form = new FormData($("pay-form"))
    const payment = await api("v1/payments", {
      orderNo, productName: form.get("productName"), amount: Number(form.get("amount")), card: form.get("card"),
    })
    $("pay-dialog").close()
    showTab("payments")
    await Promise.all([loadPayments(), loadUpcoming()])
    await openSlip(payment.tid)
  } catch (error) {
    $("pay-error").textContent = error.message
  } finally {
    button.disabled = false
  }
}

if (apiKey) enter(apiKey).catch((error) => {
  // 키가 틀렸을 때만 지웁니다. 서버가 깨어나는 중이면 새로고침으로 다시 들어올 수 있습니다.
  if (error.status === 401) sessionStorage.removeItem("apiKey")
  $("login").hidden = false
  $("login-error").textContent = error.message
})
else $("login").hidden = false
