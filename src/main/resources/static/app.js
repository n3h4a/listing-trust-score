'use strict';

const API = 'api/v1';
const inr = new Intl.NumberFormat('en-IN');
const money = (n) => '₹' + inr.format(Math.round(n));
const shortMoney = (n) => {
  if (n >= 1e7) return '₹' + +(n / 1e7).toFixed(n >= 1e8 ? 0 : 1) + 'Cr';
  if (n >= 1e5) return '₹' + +(n / 1e5).toFixed(n >= 1e6 ? 0 : 1) + 'L';
  return '₹' + +(n / 1e3).toFixed(0) + 'k';
};
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const $ = (sel, root = document) => root.querySelector(sel);

async function api(path, options = {}) {
  // Static demo (GitHub Pages): the same API, answered in the browser by demo-engine.js.
  if (window.TRUST_STATIC && window.TrustDemo) return window.TrustDemo.api(path, options);
  const res = await fetch(`${API}${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  const body = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) {
    const detail = body?.detail || body?.title || `Request failed (${res.status})`;
    const fields = body?.errors ? ' ' + body.errors.map((e) => e.field || e.defaultMessage).join(', ') : '';
    throw new Error(detail + fields);
  }
  return body;
}

const BANDS = {
  TRUSTED: { label: 'Trusted', icon: '✓', action: 'Publish normally. Eligible for a trust badge.', color: 'var(--good)' },
  REVIEW: { label: 'Review', icon: '!', action: 'Publish, and send to a moderator to look at the findings.', color: 'var(--warning)' },
  HIGH_RISK: { label: 'High risk', icon: '✕', action: 'Hold back from search until a moderator clears it.', color: 'var(--critical)' },
};
const SEVERITY = {
  HIGH: { label: 'High', icon: '✕' },
  MEDIUM: { label: 'Medium', icon: '!' },
  LOW: { label: 'Low', icon: '•' },
  INFO: { label: 'Info', icon: 'i' },
};
const EVIDENCE_LABELS = {
  askingPrice: ['Asking', money], fairPrice: ['Fair price', money],
  normalRangeLow: ['Normal from', money], normalRangeHigh: ['Normal to', money],
  askingToFairRatio: ['Asking ÷ fair', (v) => v + '×'], basedOn: ['Based on', String],
  ageYears: ['Age', (v) => v + ' yrs'], kmDriven: ['Km', (v) => inr.format(v)], kmPerYear: ['Km / year', (v) => inr.format(v)],
  listingIds: ['Listings', (v) => v.map((id) => '#' + id).join(', ')],
  pendingRcTransfers: ['Pending RC transfers', String], openComplaints: ['Open complaints', String],
  scoredListings: ['Past listings', String], highRiskListings: ['Of which high risk', String],
};

/* ---------- Tabs ---------- */
const loaded = {};
function showTab(name) {
  document.querySelectorAll('nav.tabs button').forEach((b) => b.setAttribute('aria-selected', b.dataset.tab === name));
  document.querySelectorAll('section.panel').forEach((p) => { p.hidden = p.id !== `panel-${name}`; });
  if (name === 'insights' && !loaded.insights) { loaded.insights = true; loadInsights(); }
  if (name === 'queue') loadQueue();
  history.replaceState(null, '', '#' + name);
}
document.querySelectorAll('nav.tabs button').forEach((b) => b.addEventListener('click', () => showTab(b.dataset.tab)));

/* ---------- Check a listing ---------- */
let dealers = [];
const form = $('#listing-form');

async function loadDealers() {
  dealers = await api('/dealers');
  $('#dealerId').innerHTML = dealers.map((d) =>
    `<option value="${d.id}">${esc(d.name)}${d.trustmarkCertified ? ' · Trustmark' : ''}</option>`).join('');
}

function dealerByName(name) {
  return (dealers.find((d) => d.name === name) || dealers[0])?.id;
}

const inMonths = (m) => { const d = new Date(); d.setMonth(d.getMonth() + m); return d.toISOString().slice(0, 10); };
const PRESETS = {
  clean: () => ({ dealerId: dealerByName('Pink City Motors'), make: 'Toyota', model: 'Innova 2.5 G', year: 2017,
    kmDriven: 82000, fuel: 'Diesel', transmission: 'Manual', owners: 'FIRST', askingPrice: 795000,
    registrationNumber: 'RJ14 UK 2290', insuranceValidUntil: inMonths(7), rcAvailable: true, serviceHistoryAvailable: true }),
  phantom: () => ({ dealerId: dealerByName('Quick Cash Cars'), make: 'Hyundai', model: 'Creta 1.6 SX', year: 2019,
    kmDriven: 21000, fuel: 'Diesel', transmission: 'Manual', owners: 'FIRST', askingPrice: 350000,
    registrationNumber: 'RJ14 CX 4821', insuranceValidUntil: inMonths(5), rcAvailable: false, serviceHistoryAvailable: true }),
  odometer: () => ({ dealerId: dealerByName('Quick Cash Cars'), make: 'Honda', model: 'City 1.5 V MT', year: 2016,
    kmDriven: 3100, fuel: 'Petrol', transmission: 'Manual', owners: 'SECOND', askingPrice: 590000,
    registrationNumber: 'RJ20 BT 5512', insuranceValidUntil: '', rcAvailable: true, serviceHistoryAvailable: false }),
};

function fillForm(values) {
  for (const [key, value] of Object.entries(values)) {
    const el = form.elements[key];
    if (!el) continue;
    if (el.type === 'checkbox') el.checked = !!value; else el.value = value ?? '';
  }
}

function readForm() {
  const f = form.elements;
  const num = (name) => (f[name].value === '' ? null : Number(f[name].value));
  return {
    dealerId: num('dealerId'), make: f.make.value.trim(), model: f.model.value.trim(), year: num('year'),
    kmDriven: num('kmDriven'), fuel: f.fuel.value, transmission: f.transmission.value, owners: f.owners.value,
    askingPrice: num('askingPrice'), registrationNumber: f.registrationNumber.value.trim() || null,
    rcAvailable: f.rcAvailable.checked, insuranceValidUntil: f.insuranceValidUntil.value || null,
    serviceHistoryAvailable: f.serviceHistoryAvailable.checked,
  };
}

document.querySelectorAll('.preset').forEach((b) => b.addEventListener('click', () => {
  fillForm(PRESETS[b.dataset.preset]());
  submit(false);
}));
form.addEventListener('submit', (e) => { e.preventDefault(); submit(false); });
$('#btn-publish').addEventListener('click', () => submit(true));

async function submit(publish) {
  const buttons = [$('#btn-check'), $('#btn-publish')];
  buttons.forEach((b) => { b.disabled = true; });
  const listing = readForm();
  try {
    if (publish) {
      const created = await api('/listings', { method: 'POST', body: JSON.stringify(listing) });
      renderResult(created.trustReport, listing, created.listing.id);
      loadDealers().then(() => { form.elements.dealerId.value = listing.dealerId; });
    } else {
      const report = await api('/listings/check', { method: 'POST', body: JSON.stringify(listing) });
      renderResult(report, listing, null);
    }
  } catch (err) {
    $('#result').innerHTML = `<div class="error">${esc(err.message)}</div>`;
  } finally {
    buttons.forEach((b) => { b.disabled = false; });
  }
}

function gauge(score, band) {
  const r = 56, c = 2 * Math.PI * r;
  return `<div class="gauge" role="img" aria-label="Trust score ${score} out of 100">
    <svg width="132" height="132" viewBox="0 0 132 132">
      <circle cx="66" cy="66" r="${r}" fill="none" stroke="var(--neutral-soft)" stroke-width="12"/>
      <circle cx="66" cy="66" r="${r}" fill="none" stroke="${BANDS[band].color}" stroke-width="12" stroke-linecap="round"
        stroke-dasharray="${c}" stroke-dashoffset="${c}" data-target="${c * (1 - score / 100)}" style="transition: stroke-dashoffset .6s ease"/>
    </svg>
    <div class="num"><b>${score}</b><span>out of 100</span></div>
  </div>`;
}

function priceRange(report, asking) {
  if (!report.fairPrice) return '';
  const { fairPrice: fair, normalRangeLow: low, normalRangeHigh: high } = report;
  const min = Math.min(low, asking) / 1.25, max = Math.max(high, asking) * 1.25;
  const pos = (v) => (100 * (Math.log(v) - Math.log(min)) / (Math.log(max) - Math.log(min))).toFixed(2) + '%';
  const ratio = asking / fair;
  const verdict = asking < low ? 'far below the normal range' : asking > high ? 'far above the normal range' : 'inside the normal range';
  return `<div class="price-card">
    <div class="price-line">
      <span>Asking <b>${money(asking)}</b> · fair price <b>${money(fair)}</b></span>
      <span>${ratio >= 1 ? '+' : '−'}${Math.abs(Math.round((ratio - 1) * 100))}% · ${verdict}</span>
    </div>
    <div class="range" role="img" aria-label="Normal range ${money(low)} to ${money(high)}, asking ${money(asking)}">
      <div class="track"></div>
      <div class="normal" style="left:${pos(low)}; width:calc(${pos(high)} - ${pos(low)})"></div>
      <div class="tick" style="left:${pos(fair)}"></div>
      <div class="lbl top" style="left:${pos(fair)}">fair ${shortMoney(fair)}</div>
      <div class="dot" style="left:${pos(asking)}"></div>
      <div class="lbl bottom" style="left:${pos(asking)}">asking ${shortMoney(asking)}</div>
    </div>
    <div class="legend-row">
      <span><i style="background:var(--band-fill)"></i>Normal range ${shortMoney(low)} – ${shortMoney(high)}</span>
      <span><i style="background:var(--series-1); width:2px"></i>Fair price</span>
      <span><i style="background:var(--text); border-radius:50%; width:8px"></i>Asking price</span>
    </div>
  </div>`;
}

function findingsList(findings) {
  if (!findings.length) return '<div class="allclear">✓ No problems found. Price, odometer, paperwork and dealer record all check out.</div>';
  return `<ul class="findings">${findings.map((f) => {
    const ev = Object.entries(f.evidence || {})
      .filter(([k]) => EVIDENCE_LABELS[k])
      .map(([k, v]) => `<span>${EVIDENCE_LABELS[k][0]} <b>${esc(EVIDENCE_LABELS[k][1](v))}</b></span>`).join('');
    return `<li class="finding">
      <span class="sev sev-${f.severity}"><span aria-hidden="true">${SEVERITY[f.severity].icon}</span>${SEVERITY[f.severity].label}</span>
      <span class="code">${esc(f.code)}</span>
      <span class="msg">${esc(f.message)}</span>
      ${ev ? `<span class="ev">${ev}</span>` : ''}
    </li>`;
  }).join('')}</ul>`;
}

function renderResult(report, listing, savedId) {
  const band = BANDS[report.band];
  $('#result').innerHTML = `
    <div class="result-head">
      ${gauge(report.score, report.band)}
      <div>
        <span class="band-chip band-${report.band}"><span aria-hidden="true">${band.icon}</span>${band.label}</span>
        <p class="band-action">${band.action}</p>
        <p class="saved">${savedId ? `Published as listing #${savedId}.` : 'Dry run. Nothing was saved.'}</p>
      </div>
    </div>
    ${priceRange(report, listing.askingPrice)}
    ${findingsList(report.findings)}`;
  requestAnimationFrame(() => requestAnimationFrame(() => {
    const arc = $('#result .gauge circle[data-target]');
    if (arc) arc.style.strokeDashoffset = arc.dataset.target;
  }));
}

/* ---------- Charts ---------- */
const NS = 'http://www.w3.org/2000/svg';

function tooltip(container) {
  let tip = $('.tooltip', container);
  if (!tip) { tip = document.createElement('div'); tip.className = 'tooltip'; container.appendChild(tip); }
  return {
    show(html, x, y) {
      tip.innerHTML = html;
      const w = container.clientWidth;
      tip.style.opacity = 1;
      const tw = tip.offsetWidth;
      tip.style.left = Math.max(0, Math.min(w - tw, x + 12)) + 'px';
      tip.style.top = Math.max(0, y - tip.offsetHeight - 10) + 'px';
    },
    hide() { tip.style.opacity = 0; },
  };
}

/** Rounded only at the data end, square at the baseline. */
function barPath(x0, y, x1, h, r = 4) {
  const rr = Math.min(r, (x1 - x0) / 2, h / 2);
  if (x1 - x0 < 1) return '';
  return `M${x0},${y}H${x1 - rr}Q${x1},${y} ${x1},${y + rr}V${y + h - rr}Q${x1},${y + h} ${x1 - rr},${y + h}H${x0}Z`;
}

function barChart(container, rows, { format, max }) {
  const labelW = 176, valueW = 64, barH = 22, gap = 14, width = 520;
  const height = rows.length * (barH + gap) - gap + 4;
  const plotW = width - labelW - valueW;
  const top = max ?? Math.max(...rows.map((r) => r.value));
  const svg = `<svg viewBox="0 0 ${width} ${height}" role="img" aria-label="${esc(container.dataset.title || '')}">
    ${rows.map((r, i) => {
      const y = i * (barH + gap);
      const x1 = labelW + (plotW * r.value) / top;
      return `<g class="bar" data-i="${i}">
        <rect x="0" y="${y - gap / 2}" width="${width}" height="${barH + gap}" fill="transparent"/>
        <text x="${labelW - 10}" y="${y + barH / 2 + 4}" text-anchor="end">${esc(r.label)}</text>
        <line x1="${labelW}" x2="${labelW}" y1="${y - 2}" y2="${y + barH + 2}" class="axis"/>
        <path d="${barPath(labelW, y, x1, barH)}" fill="var(--series-1)"/>
        <text class="value-label" x="${Math.max(x1, labelW) + 8}" y="${y + barH / 2 + 4}">${esc(format(r.value))}</text>
      </g>`;
    }).join('')}
  </svg>`;
  container.innerHTML = svg + `<details class="table-view"><summary>Show as table</summary>
    <table><thead><tr><th></th><th class="num">Value</th></tr></thead><tbody>
    ${rows.map((r) => `<tr><td>${esc(r.label)}</td><td class="num">${esc(format(r.value))}</td></tr>`).join('')}
    </tbody></table></details>`;
  const tip = tooltip(container);
  container.querySelectorAll('g.bar').forEach((g) => {
    g.addEventListener('mousemove', (e) => {
      const box = container.getBoundingClientRect();
      tip.show(rows[g.dataset.i].tip, e.clientX - box.left, e.clientY - box.top);
    });
    g.addEventListener('mouseleave', tip.hide);
  });
}

function fitChart(container, card) {
  const width = 1040, height = 440, m = { l: 64, r: 16, t: 12, b: 44 };
  const pts = card.points;
  const lo = Math.min(...pts.flatMap((p) => [p.actualPrice, p.predictedPrice])) / 1.15;
  const hi = Math.max(...pts.flatMap((p) => [p.actualPrice, p.predictedPrice])) * 1.15;
  const lx = (v) => m.l + ((Math.log(v) - Math.log(lo)) / (Math.log(hi) - Math.log(lo))) * (width - m.l - m.r);
  const ly = (v) => height - m.b - ((Math.log(v) - Math.log(lo)) / (Math.log(hi) - Math.log(lo))) * (height - m.t - m.b);
  const ticks = [3e4, 1e5, 3e5, 1e6, 3e6, 1e7].filter((t) => t >= lo && t <= hi);
  const f = card.normalRangeFactor;
  const inside = (p) => p.actualPrice >= p.predictedPrice / f && p.actualPrice <= p.predictedPrice * f;
  const outCount = pts.filter((p) => !inside(p)).length;

  // Normal band: actual between predicted / f and predicted * f.
  const band = `M${lx(lo)},${ly(lo * f)} L${lx(hi / f)},${ly(hi)} L${lx(hi)},${ly(hi)} L${lx(hi)},${ly(hi / f)} L${lx(lo * f)},${ly(lo)} L${lx(lo)},${ly(lo)} Z`;
  const dots = (filter, color) => pts.map((p, i) => (filter(p)
    ? `<circle cx="${lx(p.predictedPrice).toFixed(1)}" cy="${ly(p.actualPrice).toFixed(1)}" r="3.5" fill="${color}" fill-opacity="0.75" stroke="var(--surface)" stroke-width="1" data-i="${i}"/>`
    : '')).join('');

  container.innerHTML = `
    <div class="legend">
      <span style="--c: var(--series-1)">Inside normal range (${pts.length - outCount})</span>
      <span style="--c: var(--series-2)">Outside: would be flagged (${outCount})</span>
    </div>
    <svg viewBox="0 0 ${width} ${height}" role="img" aria-label="Scatter of predicted against actual price for ${pts.length} held-out listings">
      <g class="grid">${ticks.map((t) => `<line x1="${m.l}" x2="${width - m.r}" y1="${ly(t)}" y2="${ly(t)}"/>`).join('')}</g>
      <path d="${band}" fill="var(--band-fill)" opacity="0.7"/>
      <line x1="${lx(lo)}" y1="${ly(lo)}" x2="${lx(hi)}" y2="${ly(hi)}" stroke="var(--text-3)" stroke-width="1.5" stroke-dasharray="4 4"/>
      ${dots(inside, 'var(--series-1)')}
      ${dots((p) => !inside(p), 'var(--series-2)')}
      <line class="axis" x1="${m.l}" x2="${width - m.r}" y1="${height - m.b}" y2="${height - m.b}"/>
      ${ticks.map((t) => `<text x="${lx(t)}" y="${height - m.b + 18}" text-anchor="middle">${shortMoney(t)}</text>`).join('')}
      ${ticks.map((t) => `<text x="${m.l - 8}" y="${ly(t) + 4}" text-anchor="end">${shortMoney(t)}</text>`).join('')}
      <text x="${(m.l + width - m.r) / 2}" y="${height - 6}" text-anchor="middle">Fair price predicted by the model</text>
      <text transform="translate(14 ${(m.t + height - m.b) / 2}) rotate(-90)" text-anchor="middle">Actual listed price</text>
      <text x="${lx(hi / 1.6)}" y="${ly(hi / 1.6) - 8}" text-anchor="end">predicted = actual</text>
    </svg>
    <details class="table-view"><summary>Show model accuracy as a table</summary>
      <table><tbody>
        <tr><td>Listings used for training</td><td class="num">${inr.format(card.trainingRows)}</td></tr>
        <tr><td>Held-out listings scored</td><td class="num">${inr.format(card.holdoutRows)}</td></tr>
        <tr><td>R² on log price</td><td class="num">${card.r2}</td></tr>
        <tr><td>Median error</td><td class="num">${card.medianErrorPercent}%</td></tr>
        <tr><td>Inside the normal range</td><td class="num">${card.withinNormalRange}%</td></tr>
      </tbody></table></details>`;

  const svg = $('svg', container);
  const tip = tooltip(container);
  svg.addEventListener('mousemove', (e) => {
    const box = svg.getBoundingClientRect();
    const scale = width / box.width;
    const mx = (e.clientX - box.left) * scale, my = (e.clientY - box.top) * scale;
    let best = null, bestD = (14 * scale) ** 2;
    pts.forEach((p) => {
      const d = (lx(p.predictedPrice) - mx) ** 2 + (ly(p.actualPrice) - my) ** 2;
      if (d < bestD) { bestD = d; best = p; }
    });
    if (!best) return tip.hide();
    const cbox = container.getBoundingClientRect();
    const diff = Math.round((best.actualPrice / best.predictedPrice - 1) * 100);
    tip.show(`<b>${esc(best.title)}</b>Actual ${money(best.actualPrice)}<br>Predicted ${money(best.predictedPrice)} (${diff >= 0 ? '+' : ''}${diff}%)`,
      e.clientX - cbox.left, e.clientY - cbox.top);
  });
  svg.addEventListener('mouseleave', tip.hide);
}

const FINDING_NAMES = {
  PRICE_TOO_LOW: 'Price far below market', PRICE_HIGH: 'Price far above market',
  ODOMETER_SUSPICIOUSLY_LOW: 'Odometer too low for age', MILEAGE_VERY_HIGH: 'Taxi-level mileage',
};

async function loadInsights() {
  try {
    const [audit, card] = await Promise.all([api('/market/audit'), api('/market/model-card')]);
    const seller = audit.flaggedBySellerType;
    const dupPct = (100 * audit.exactDuplicateRows / audit.totalRows).toFixed(1);
    const tm = seller['Trustmark Dealer'];
    $('#kpis').innerHTML = [
      ['Listings analysed', inr.format(audit.totalRows), `${inr.format(audit.distinctRows)} distinct`],
      ['Exact duplicate rows', dupPct + '%', `${inr.format(audit.exactDuplicateRows)} rows repeat an earlier row`],
      ['Median price error', card.medianErrorPercent + '%', `R² ${card.r2} on listings the model never saw`],
      ['Trustmark listings flagged', tm ? tm.flaggedPercent + '%' : 'n/a',
        `vs ${seller.Dealer?.flaggedPercent}% dealers, ${seller.Individual?.flaggedPercent}% individuals`],
    ].map(([label, value, note]) => `<div class="card kpi"><div class="label">${label}</div><div class="value">${value}</div><div class="note">${note}</div></div>`).join('');

    const order = ['Trustmark Dealer', 'Dealer', 'Individual'].filter((k) => seller[k]);
    barChart($('#chart-seller'), order.map((k) => ({
      label: k, value: seller[k].flaggedPercent,
      tip: `<b>${esc(k)}</b>${inr.format(seller[k].flaggedRows)} of ${inr.format(seller[k].rows)} listings flagged`,
    })), { format: (v) => v + '%' });

    const counts = Object.entries(audit.findingCounts).sort((a, b) => b[1] - a[1]);
    barChart($('#chart-findings'), counts.map(([code, n]) => ({
      label: FINDING_NAMES[code] || code, value: n,
      tip: `<b>${esc(FINDING_NAMES[code] || code)}</b>${n} listings · e.g. ${esc(audit.examplesByFinding[code]?.[0]?.title || '')}`,
    })), { format: (v) => inr.format(v) });

    $('#fit-sub').textContent = `Each dot is one of ${inr.format(card.holdoutRows)} listings held out from training. `
      + `The shaded band is the normal range (fair price ÷ ${card.normalRangeFactor} to × ${card.normalRangeFactor}); `
      + `${card.withinNormalRange}% of listings fall inside it. Dots outside would be flagged.`;
    fitChart($('#chart-fit'), card);
  } catch (err) {
    $('#kpis').innerHTML = `<div class="error">${esc(err.message)}</div>`;
  }
}

/* ---------- Moderation queue ---------- */
let queueBand = 'HIGH_RISK';
document.querySelectorAll('.seg button').forEach((b) => b.addEventListener('click', () => {
  queueBand = b.dataset.band;
  document.querySelectorAll('.seg button').forEach((x) => x.setAttribute('aria-pressed', x === b));
  loadQueue();
}));

async function loadQueue() {
  const el = $('#queue');
  try {
    const [page, dealerList] = await Promise.all([api(`/listings?band=${queueBand}&size=50`), api('/dealers')]);
    const names = Object.fromEntries(dealerList.map((d) => [d.id, d.name]));
    if (!page.content.length) {
      el.innerHTML = `<div class="empty">No ${BANDS[queueBand].label.toLowerCase()} listings yet. Publish one from “Check a listing”.</div>`;
      return;
    }
    el.innerHTML = `<table class="queue-table"><thead><tr>
        <th class="num">Score</th><th>Car</th><th>Dealer</th><th class="num">Asking</th><th>Registration</th><th>Status</th>
      </tr></thead><tbody>
      ${page.content.map((l) => `<tr class="row" data-id="${l.id}" tabindex="0">
        <td class="num"><span class="score-pill band-${l.trustBand}">${l.trustScore}</span></td>
        <td>${esc(l.year)} ${esc(l.make)} ${esc(l.model)}<br><small style="color:var(--text-3)">${inr.format(l.kmDriven)} km · #${l.id}</small></td>
        <td>${esc(names[l.dealerId] || l.dealerId)}</td>
        <td class="num">${money(l.askingPrice)}</td>
        <td>${esc(l.registrationNumber || '—')}</td>
        <td>${esc(l.status)}</td>
      </tr>`).join('')}</tbody></table>`;
    el.querySelectorAll('tr.row').forEach((tr) => {
      const toggle = async () => {
        const next = tr.nextElementSibling;
        if (next?.classList.contains('detail')) { next.remove(); return; }
        const report = await api(`/listings/${tr.dataset.id}/trust-report`);
        const row = document.createElement('tr');
        row.className = 'detail';
        row.innerHTML = `<td colspan="6">${findingsList(report.findings)}</td>`;
        tr.after(row);
      };
      tr.addEventListener('click', toggle);
      tr.addEventListener('keydown', (e) => { if (e.key === 'Enter') toggle(); });
    });
  } catch (err) {
    el.innerHTML = `<div class="error">${esc(err.message)}</div>`;
  }
}

/* ---------- Start ---------- */
loadDealers()
  .then(() => fillForm(PRESETS.clean()))
  .catch((err) => { $('#result').innerHTML = `<div class="error">Could not reach the API: ${esc(err.message)}</div>`; });
if (window.TRUST_STATIC) {
  $('#api-docs-link').hidden = true;
  $('#static-note').hidden = false;
  $('#reset-demo').addEventListener('click', (e) => {
    e.preventDefault();
    window.TrustDemo.reset();
    location.reload();
  });
}
showTab(['insights', 'queue'].includes(location.hash.slice(1)) ? location.hash.slice(1) : 'check');
