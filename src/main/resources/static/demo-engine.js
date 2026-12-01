'use strict';

/*
 * Browser version of the Listing Trust Score API, used by the static demo on GitHub Pages.
 *
 * It mirrors the Java service line for line: the price model (PriceModel.estimate), the five checks,
 * the scorer and the endpoints the demo page calls. The price model's trained parameters, the market
 * audit and the model card are exported by StaticDemoExporter, so the numbers are identical to the
 * Java service. PriceModelParityTest and the parity script in scripts/ keep the two in step.
 *
 * Published listings and dealers are kept in this browser's localStorage only.
 */
(function () {
  if (!window.TRUST_STATIC) return;
  const DATA = 'data/';
  const STORE_KEY = 'trust-demo-state-v1';

  /* ---------- Price model (PriceModel.estimate) ---------- */

  const norm = (v) => String(v).trim().toLowerCase();
  const OWNER_ORDINAL = { TEST_DRIVE_CAR: 0, FIRST: 1, SECOND: 2, THIRD: 3, FOURTH_OR_MORE: 4 };

  function modelKey(spec) {
    return norm(spec.make) + ' ' + norm(spec.model.trim().split(/\s+/)[0]);
  }

  function knows(feature, category) {
    const c = norm(category);
    return c === feature.baseline || feature.columns.includes(c);
  }

  function encode(feature, category, x, offset) {
    const i = feature.columns.indexOf(norm(category));
    if (i >= 0) x[offset + i] = 1;
  }

  function estimate(m, spec, currentYear, marketIndex) {
    let key;
    let match;
    if (knows(m.modelKey, modelKey(spec))) {
      key = modelKey(spec);
      match = 'MODEL';
    } else if (knows(m.modelKey, m.makePrefix + norm(spec.make))) {
      key = m.makePrefix + norm(spec.make);
      match = 'MAKE';
    } else {
      return null;
    }
    const width = 4 + m.fuel.columns.length + m.transmission.columns.length
      + m.sellerType.columns.length + m.modelKey.columns.length;
    const x = new Array(width).fill(0);
    const age = Math.max(0, Math.min(m.maxAge, currentYear - spec.year));
    x[0] = age;
    x[1] = age * age;
    x[2] = Math.log1p(Math.max(0, spec.kmDriven));
    x[3] = OWNER_ORDINAL[spec.owners];
    let offset = 4;
    encode(m.fuel, spec.fuel, x, offset); offset += m.fuel.columns.length;
    encode(m.transmission, spec.transmission, x, offset); offset += m.transmission.columns.length;
    encode(m.sellerType, spec.sellerType, x, offset); offset += m.sellerType.columns.length;
    encode(m.modelKey, key, x, offset);
    let logPrice = m.coefficients[0];
    for (let i = 0; i < x.length; i++) logPrice += m.coefficients[i + 1] * x[i];
    const fair = Math.exp(logPrice) * marketIndex;
    const band = Math.exp(2 * m.logStdDev);
    return {
      fairPrice: Math.round(fair),
      lowerBound: Math.round(fair / band),
      upperBound: Math.round(fair * band),
      logStdDev: m.logStdDev,
      match,
      comparableCount: m.listingsPerKey[key] || 0,
    };
  }

  /* ---------- Checks (checks/*.java) ---------- */

  const PENALTY = { HIGH: 35, MEDIUM: 15, LOW: 5, INFO: 0 };
  const SEVERITY_ORDER = ['HIGH', 'MEDIUM', 'LOW', 'INFO'];
  const rupees = (n) => (n < 0 ? '-' : '') + '₹' + new Intl.NumberFormat('en-IN').format(Math.abs(n));
  const finding = (code, severity, message, evidence = {}) => ({ code, severity, message, evidence });

  function normaliseRegistration(raw) {
    if (raw == null || String(raw).trim() === '') return null;
    return String(raw).toUpperCase().replace(/[\s.\-]/g, '');
  }
  const isValidRegistration = (r) => /^[A-Z]{2}\d{1,2}[A-Z]{0,3}\d{4}$/.test(r) || /^\d{2}BH\d{4}[A-Z]{1,2}$/.test(r);

  function dealerHistoryCheck(f) {
    const d = f.dealer;
    const out = [];
    if (d.pendingRcTransfers > 0) {
      out.push(finding('DEALER_PENDING_RC_TRANSFERS', d.pendingRcTransfers >= 3 ? 'MEDIUM' : 'LOW',
        `${d.name} has ${d.pendingRcTransfers} sold car(s) whose RC is still not transferred after 60 days.`,
        { pendingRcTransfers: d.pendingRcTransfers }));
    }
    if (d.openComplaints > 0) {
      out.push(finding('DEALER_OPEN_COMPLAINTS', d.openComplaints >= 5 ? 'MEDIUM' : 'LOW',
        `${d.name} has ${d.openComplaints} unresolved complaint(s).`, { openComplaints: d.openComplaints }));
    }
    if (d.scoredListings >= 10) {
      const share = d.highRiskListings / d.scoredListings;
      if (share > 0.2) {
        out.push(finding('DEALER_HIGH_RISK_HISTORY', 'MEDIUM',
          `${Math.round(share * 100)}% of this dealer's previous listings were rated high risk.`,
          { scoredListings: d.scoredListings, highRiskListings: d.highRiskListings }));
      }
    }
    return out;
  }

  function documentCheck(f) {
    const out = [];
    const reg = normaliseRegistration(f.registrationNumber);
    if (reg !== null && !isValidRegistration(reg)) {
      out.push(finding('INVALID_REGISTRATION_NUMBER', 'MEDIUM',
        `"${f.registrationNumber}" is not a valid Indian registration number.`));
    }
    if (!f.rcAvailable) {
      out.push(finding('RC_NOT_AVAILABLE', 'HIGH',
        'The registration certificate (RC) is not available. Without it ownership cannot be transferred,'
        + " and the seller keeps getting the car's challans."));
    }
    if (!f.insuranceValidUntil || f.insuranceValidUntil < f.today) {
      out.push(finding('INSURANCE_EXPIRED', 'LOW', 'Insurance has expired or was not provided.'));
    }
    if (!f.serviceHistoryAvailable) {
      out.push(finding('NO_SERVICE_HISTORY', 'INFO',
        'No service history provided, so the odometer reading cannot be cross-checked.'));
    }
    return out;
  }

  function duplicateCheck(f) {
    const other = [];
    const same = [];
    const print = [];
    for (const m of f.duplicates) {
      if (m.type === 'REGISTRATION') (m.dealerId === f.dealer.dealerId ? same : other).push(m.listingId);
      else print.push(m.listingId);
    }
    const out = [];
    if (other.length) {
      out.push(finding('DUPLICATE_REGISTRATION_OTHER_DEALER', 'HIGH',
        'This registration number is already listed by another dealer. Only one of them can have the car.',
        { listingIds: other }));
    }
    if (same.length) {
      out.push(finding('DUPLICATE_REGISTRATION_SAME_DEALER', 'MEDIUM',
        'The dealer already has an active listing for this registration number.', { listingIds: same }));
    }
    if (print.length) {
      out.push(finding('POSSIBLE_CLONED_LISTING', 'MEDIUM',
        'Another active listing has the same model, year, fuel, gearbox and almost the same odometer reading'
        + ' but a different or missing registration number.', { listingIds: print }));
    }
    return out;
  }

  function mileageCheck(f) {
    const age = f.todayYear - f.spec.year;
    const km = f.spec.kmDriven;
    const kmPerYear = Math.trunc(km / Math.max(age, 1));
    const evidence = { ageYears: age, kmDriven: km, kmPerYear };
    if (age >= 2 && km < 1000) {
      return [finding('ODOMETER_SUSPICIOUSLY_LOW', 'HIGH',
        `Only ${km} km on a ${age}-year-old car. The odometer may have been tampered with or the reading entered wrongly.`,
        evidence)];
    }
    if (age >= 3 && kmPerYear < 1500) {
      return [finding('ODOMETER_SUSPICIOUSLY_LOW', 'MEDIUM',
        `About ${kmPerYear} km a year over ${age} years is far below the usual 8,000-15,000 km.`
        + ' Ask for service records to confirm the reading.', evidence)];
    }
    if (kmPerYear > 40000) {
      return [finding('MILEAGE_VERY_HIGH', 'LOW', `About ${kmPerYear} km a year suggests taxi or fleet use.`, evidence)];
    }
    return [];
  }

  function priceCheck(f) {
    if (!f.priceEstimate) {
      return [finding('PRICE_UNVERIFIED', 'LOW', `No market data for ${f.spec.make}, so the price could not be checked.`)];
    }
    const e = f.priceEstimate;
    const ratio = f.askingPrice / e.fairPrice;
    const z = Math.log(ratio) / e.logStdDev;
    const evidence = {
      askingPrice: f.askingPrice,
      fairPrice: e.fairPrice,
      normalRangeLow: e.lowerBound,
      normalRangeHigh: e.upperBound,
      askingToFairRatio: Math.round(ratio * 100) / 100,
      basedOn: e.match === 'MODEL' ? `${e.comparableCount} listings of the same model`
        : 'average for the brand (model not in market data)',
    };
    const adjust = (s) => (e.match === 'MODEL' ? s : ({ HIGH: 'MEDIUM', MEDIUM: 'LOW' }[s] || s));
    if (z < -2) {
      return [finding('PRICE_TOO_LOW', adjust('HIGH'),
        `Asking ${rupees(f.askingPrice)} is ${Math.round((1 - ratio) * 100)}% below the fair price of `
        + `${rupees(e.fairPrice)}. Prices this far below market are a common bait in used-car scams.`, evidence)];
    }
    if (z > 2) {
      return [finding('PRICE_HIGH', adjust('MEDIUM'),
        `Asking ${rupees(f.askingPrice)} is ${Math.round((ratio - 1) * 100)}% above the fair price of ${rupees(e.fairPrice)}.`,
        evidence)];
    }
    return [];
  }

  // Same order the Spring context injects the checks in, so ties within a severity sort the same way.
  const CHECKS = [dealerHistoryCheck, documentCheck, duplicateCheck, mileageCheck, priceCheck];

  function score(facts) {
    const findings = CHECKS.flatMap((check) => check(facts))
      .map((fd, i) => ({ fd, i }))
      .sort((a, b) => SEVERITY_ORDER.indexOf(a.fd.severity) - SEVERITY_ORDER.indexOf(b.fd.severity) || a.i - b.i)
      .map((x) => x.fd);
    const value = Math.max(0, 100 - findings.reduce((sum, fd) => sum + PENALTY[fd.severity], 0));
    const anyHigh = findings.some((fd) => fd.severity === 'HIGH');
    const band = value >= 80 && !anyHigh ? 'TRUSTED' : value >= 50 ? 'REVIEW' : 'HIGH_RISK';
    return { score: value, band, findings };
  }

  /* ---------- State (the database, in localStorage) ---------- */

  const isoDate = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  let state = null;
  let model = null;
  let files = {};

  function save() {
    try { localStorage.setItem(STORE_KEY, JSON.stringify(state)); } catch (e) { /* storage unavailable: keep in memory */ }
  }

  function load() {
    try {
      const raw = localStorage.getItem(STORE_KEY);
      if (raw) return JSON.parse(raw);
    } catch (e) { /* ignore */ }
    return null;
  }

  class ApiError extends Error {
    constructor(status, detail) { super(detail); this.status = status; }
  }

  /* ---------- Service (ListingService / DealerService) ---------- */

  const dealerById = (id) => {
    const d = state.dealers.find((x) => x.id === Number(id));
    if (!d) throw new ApiError(404, `Dealer ${id} not found`);
    return d;
  };

  function dealerResponse(d) {
    const own = state.listings.filter((l) => l.dealerId === d.id);
    return { ...d, listings: own.length, highRiskListings: own.filter((l) => l.trustBand === 'HIGH_RISK').length };
  }

  function validate(r) {
    const errors = [];
    if (r.dealerId == null) errors.push('dealerId');
    if (!r.make || !String(r.make).trim()) errors.push('make');
    if (!r.model || !String(r.model).trim()) errors.push('model');
    if (r.year == null || r.year < 1980) errors.push('year');
    if (r.kmDriven == null || r.kmDriven < 0 || r.kmDriven > 2000000) errors.push('kmDriven');
    if (!/^(petrol|diesel|cng|lpg|electric)$/i.test(r.fuel || '')) errors.push('fuel');
    if (!/^(manual|automatic)$/i.test(r.transmission || '')) errors.push('transmission');
    if (!(r.owners in OWNER_ORDINAL)) errors.push('owners');
    if (r.askingPrice == null || r.askingPrice <= 0 || r.askingPrice > 1e9) errors.push('askingPrice');
    if (r.registrationNumber && r.registrationNumber.length > 20) errors.push('registrationNumber');
    if (errors.length) throw new ApiError(400, 'Invalid request content. Check: ' + errors.join(', '));
  }

  function evaluate(r) {
    validate(r);
    const dealer = dealerById(r.dealerId);
    const now = new Date();
    if (r.year > now.getFullYear() + 1) throw new ApiError(400, `year ${r.year} is in the future`);
    const spec = {
      make: r.make.trim(), model: r.model.trim(), year: r.year, kmDriven: r.kmDriven, fuel: r.fuel,
      transmission: r.transmission, sellerType: dealer.trustmarkCertified ? 'Trustmark Dealer' : 'Dealer', owners: r.owners,
    };
    const registration = normaliseRegistration(r.registrationNumber);
    const priceEstimate = estimate(model, spec, now.getFullYear(), 1.0);

    const active = state.listings.filter((l) => l.status === 'ACTIVE');
    const duplicates = [];
    if (registration) {
      active.filter((l) => l.registrationNumber === registration)
        .forEach((l) => duplicates.push({ listingId: l.id, dealerId: l.dealerId, type: 'REGISTRATION' }));
    }
    const tolerance = Math.round(spec.kmDriven * 0.01);
    active.filter((l) => l.modelKey === modelKey(spec) && l.year === spec.year
        && l.fuel.toLowerCase() === spec.fuel.toLowerCase() && l.transmission.toLowerCase() === spec.transmission.toLowerCase()
        && l.kmDriven >= spec.kmDriven - tolerance && l.kmDriven <= spec.kmDriven + tolerance)
      .filter((l) => !registration || l.registrationNumber == null || l.registrationNumber !== registration)
      .forEach((l) => duplicates.push({ listingId: l.id, dealerId: l.dealerId, type: 'FINGERPRINT' }));

    const own = state.listings.filter((l) => l.dealerId === dealer.id);
    const facts = {
      spec, askingPrice: r.askingPrice, registrationNumber: r.registrationNumber, rcAvailable: !!r.rcAvailable,
      insuranceValidUntil: r.insuranceValidUntil || null, serviceHistoryAvailable: !!r.serviceHistoryAvailable,
      today: isoDate(now), todayYear: now.getFullYear(), priceEstimate, duplicates,
      dealer: {
        dealerId: dealer.id, name: dealer.name, trustmarkCertified: dealer.trustmarkCertified,
        scoredListings: own.length, highRiskListings: own.filter((l) => l.trustBand === 'HIGH_RISK').length,
        openComplaints: dealer.openComplaints, pendingRcTransfers: dealer.pendingRcTransfers,
      },
    };
    return { spec, registration, result: score(facts), fairPrice: priceEstimate ? priceEstimate.fairPrice : null };
  }

  function reportResponse(listingId, result, fairPrice, createdAt) {
    const factor = Math.exp(2 * model.logStdDev);
    return {
      listingId, score: result.score, band: result.band, fairPrice,
      normalRangeLow: fairPrice == null ? null : Math.round(fairPrice / factor),
      normalRangeHigh: fairPrice == null ? null : Math.round(fairPrice * factor),
      findings: result.findings, createdAt,
    };
  }

  function listingResponse(l) {
    const { modelKey: _key, report: _report, createdAt: _created, ...rest } = l;
    return rest;
  }

  function createListing(r) {
    const ev = evaluate(r);
    const id = state.nextListingId++;
    const createdAt = new Date().toISOString();
    const listing = {
      id, dealerId: Number(r.dealerId), make: ev.spec.make, model: ev.spec.model, modelKey: modelKey(ev.spec),
      year: ev.spec.year, kmDriven: ev.spec.kmDriven, fuel: ev.spec.fuel, transmission: ev.spec.transmission,
      owners: ev.spec.owners, askingPrice: r.askingPrice, registrationNumber: ev.registration, status: 'ACTIVE',
      trustScore: ev.result.score, trustBand: ev.result.band, createdAt,
      report: reportResponse(id, ev.result, ev.fairPrice, createdAt),
    };
    state.listings.push(listing);
    save();
    return { listing: listingResponse(listing), trustReport: listing.report };
  }

  function seed() {
    state = { dealers: [], listings: [], nextListingId: 1 };
    state.dealers.push({ id: 1, name: 'Pink City Motors', city: 'Jaipur', trustmarkCertified: true, openComplaints: 0, pendingRcTransfers: 0 });
    state.dealers.push({ id: 2, name: 'Quick Cash Cars', city: 'Jaipur', trustmarkCertified: false, openComplaints: 2, pendingRcTransfers: 3 });
    const d = new Date(); d.setMonth(d.getMonth() + 8);
    const insurance = isoDate(d);
    const base = { fuel: 'Diesel', transmission: 'Manual', owners: 'FIRST', serviceHistoryAvailable: true, insuranceValidUntil: insurance };
    createListing({ ...base, dealerId: 1, make: 'Hyundai', model: 'Creta 1.6 SX', year: 2019, kmDriven: 58000, askingPrice: 1150000, registrationNumber: 'RJ14 CX 4821', rcAvailable: true });
    createListing({ ...base, dealerId: 1, make: 'Maruti', model: 'Swift VDI', year: 2018, kmDriven: 64000, askingPrice: 520000, registrationNumber: 'RJ14 AB 1001', rcAvailable: true });
    createListing({ ...base, dealerId: 2, make: 'Honda', model: 'City 1.5 V MT', year: 2017, kmDriven: 4200, fuel: 'Petrol', owners: 'SECOND', askingPrice: 610000, registrationNumber: 'RJ20 KD 7310', rcAvailable: true, insuranceValidUntil: null, serviceHistoryAvailable: false });
    createListing({ ...base, dealerId: 2, make: 'Maruti', model: 'Swift VDI', year: 2018, kmDriven: 64300, askingPrice: 210000, registrationNumber: null, rcAvailable: false, insuranceValidUntil: null, serviceHistoryAvailable: false });
  }

  async function init() {
    const names = ['model', 'audit', 'model-card'];
    const loaded = await Promise.all(names.map((n) => fetch(DATA + n + '.json').then((r) => {
      if (!r.ok) throw new Error(`Could not load ${n}.json`);
      return r.json();
    })));
    names.forEach((n, i) => { files[n] = loaded[i]; });
    model = files.model;
    state = load();
    if (!state) { seed(); save(); }
  }

  const ready = init();

  async function api(path, options = {}) {
    await ready;
    const method = (options.method || 'GET').toUpperCase();
    const body = options.body ? JSON.parse(options.body) : null;
    const url = new URL(path, 'http://demo');
    const p = url.pathname;
    let m;
    try {
      if (p === '/dealers' && method === 'GET') return state.dealers.map(dealerResponse);
      if ((m = p.match(/^\/dealers\/(\d+)$/)) && method === 'GET') return dealerResponse(dealerById(m[1]));
      if (p === '/listings/check' && method === 'POST') {
        const ev = evaluate(body);
        return reportResponse(null, ev.result, ev.fairPrice, new Date().toISOString());
      }
      if (p === '/listings' && method === 'POST') return createListing(body);
      if (p === '/listings' && method === 'GET') {
        const band = url.searchParams.get('band');
        if (!['TRUSTED', 'REVIEW', 'HIGH_RISK'].includes(band)) throw new ApiError(400, `Invalid value for 'band': ${band}`);
        const size = Number(url.searchParams.get('size') || 20);
        const all = state.listings.filter((l) => l.status === 'ACTIVE' && l.trustBand === band)
          .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id);
        return {
          content: all.slice(0, size).map(listingResponse),
          page: { size, number: 0, totalElements: all.length, totalPages: Math.ceil(all.length / size) },
        };
      }
      if ((m = p.match(/^\/listings\/(\d+)\/trust-report$/))) {
        const l = state.listings.find((x) => x.id === Number(m[1]));
        if (!l) throw new ApiError(404, `Listing ${m[1]} not found`);
        return l.report;
      }
      if (p === '/market/audit') return files.audit;
      if (p === '/market/model-card') return files['model-card'];
      throw new ApiError(404, `No demo route for ${method} ${p}`);
    } catch (err) {
      if (err instanceof ApiError) throw err;
      throw new ApiError(500, err.message);
    }
  }

  function reset() {
    try { localStorage.removeItem(STORE_KEY); } catch (e) { /* ignore */ }
    seed();
    save();
  }

  window.TrustDemo = { api, reset, estimate: (spec, year, index) => ready.then(() => estimate(model, spec, year, index ?? 1.0)) };
}());
