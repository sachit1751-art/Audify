import React, { useCallback, useEffect, useRef, useState } from 'react';

const API = 'https://vcvphndevmpktmnkmdyq.supabase.co/functions/v1/audify-ratings';
const KEY = 'sb_publishable__uS41j_tBreoPFuihKFbyw_FsIKjmLb';
const number = value => Number(value || 0).toLocaleString();
const countryName = code => {
  try { return new Intl.DisplayNames(['en'], { type: 'region' }).of(code) || code; }
  catch { return code; }
};

function Distribution({ rows, total }) {
  if (!rows.length || !total) return <p className="empty">Ratings will appear here as people share feedback.</p>;
  return <div className="distribution">{[5,4,3,2,1].map(score => {
    const item = rows.find(row => Number(row.score) === score);
    const count = Number(item?.responses || 0);
    const pct = Math.round(count / total * 100);
    return <div className="distribution-row" key={score}>
      <span className="score">{score}<span aria-hidden="true"> ★</span></span>
      <div className="bar-track" role="progressbar" aria-label={score + ' star ratings'} aria-valuemin="0" aria-valuemax="100" aria-valuenow={pct}><span className="bar-fill" style={{width:pct + '%'}} /></div>
      <span className="count">{number(count)}</span>
    </div>;
  })}</div>;
}

function Countries({ rows, total }) {
  if (!rows.length) return <p className="empty">Country totals will appear when ratings arrive.</p>;
  return <div className="country-list">{rows.slice().sort((a,b) => Number(b.responses)-Number(a.responses)).map(row => {
    const code = String(row.countryCode || 'ZZ');
    const count = Number(row.responses || 0);
    const share = total ? (count / total * 100).toFixed(1) : '0.0';
    return <div className="country-row" key={code}>
      <span className="country-name">{countryName(code)} <span className="country-code">{code}</span></span>
      <strong>{number(count)}</strong><span className="country-share">{share}%</span>
    </div>;
  })}</div>;
}

function Activity({ rows }) {
  const max = Math.max(1, ...rows.map(row => Number(row.responses || 0)));
  if (!rows.length || !rows.some(row => Number(row.responses || 0) > 0)) return <div className="activity-empty">Daily activity will build as new ratings come in.</div>;
  return <div className="activity-chart" role="img" aria-label="Daily rating activity for the last 30 days">{rows.map(row => {
    const count = Number(row.responses || 0);
    const height = Math.max(count ? 5 : 1, count / max * 100);
    return <div className="activity-column" key={row.date} title={row.date + ': ' + number(count) + ' ratings'}>
      <span className="activity-bar" style={{height:height + '%'}} /><span className="activity-label">{row.date?.slice(8,10)}</span>
    </div>;
  })}</div>;
}

export default function App() {
  const [days, setDays] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [updated, setUpdated] = useState(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const requestRef = useRef(null);

  const load = useCallback(async (manual = false) => {
    requestRef.current?.abort();
    const controller = new AbortController();
    requestRef.current = controller;
    if (manual) setRefreshing(true);
    try {
      const timeout = window.setTimeout(() => controller.abort(), 9000);
      const response = await fetch(API, {
        method:'POST',
        headers:{'Content-Type':'application/json', apikey:KEY},
        cache:'no-store',
        signal:controller.signal,
        body:JSON.stringify({action:'stats', days})
      }).finally(() => window.clearTimeout(timeout));
      const result = await response.json();
      if (!response.ok) throw new Error(result.error || 'Could not load rating statistics.');
      setData({
        totalResponses:Number(result.totalResponses || 0),
        averageRating:result.averageRating == null ? null : Number(result.averageRating),
        countryCount:Number(result.countryCount || 0),
        distribution:Array.isArray(result.distribution) ? result.distribution : [],
        countries:Array.isArray(result.countries) ? result.countries : [],
        trend:Array.isArray(result.trend) ? result.trend : []
      });
      setUpdated(new Date());
      setError('');
    } catch (err) {
      if (requestRef.current === controller) setError(err.name === 'AbortError' ? 'The statistics request timed out. Retrying automatically.' : (err.message || 'Unable to reach the statistics service.'));
    } finally {
      if (requestRef.current === controller) {
        requestRef.current = null;
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, [days]);

  useEffect(() => {
    let active = true;
    let timer;
    const poll = async () => {
      await load();
      if (active) timer = window.setTimeout(poll, 5000);
    };
    poll();
    return () => {
      active = false;
      window.clearTimeout(timer);
      requestRef.current?.abort();
    };
  }, [load]);

  const average = data?.averageRating == null ? '—' : data.averageRating.toFixed(2);
  const lastUpdated = updated ? updated.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit',second:'2-digit'}) : 'Waiting for data';
  const rangeLabel = days === 0 ? 'All-time' : 'Last ' + days + ' days';

  return <div className="app-shell">
    <main className="page">
      <header className="site-header">
        <a className="brand" href="https://github.com/sachit1751-art/Audify" target="_blank" rel="noreferrer" aria-label="Audify project on GitHub">
          <span className="brand-mark" aria-hidden="true">A</span><span className="brand-name">audify<span>.</span></span>
        </a>
        <div className="header-right">
          <span className={'live-state' + (error ? ' is-error' : '')}><i aria-hidden="true" />{error ? 'Connection issue' : 'Live statistics'}</span>
          <button className="refresh-button" type="button" onClick={() => load(true)} disabled={refreshing}>
            <svg viewBox="0 0 20 20" aria-hidden="true"><path d="M16.2 8A6.4 6.4 0 0 0 5.1 5.2L3.7 6.6M3.7 6.6V3.8M3.7 6.6h2.8M3.8 12a6.4 6.4 0 0 0 11.1 2.8l1.4-1.4m0 0v2.8m0-2.8h-2.8" /></svg>
            {refreshing ? 'Refreshing' : 'Refresh'}
          </button>
        </div>
      </header>
      <section className="intro">
        <div><p className="eyebrow">AUDIFY · COMMUNITY DATA</p><h1>Real feedback.<br/><span>At a glance.</span></h1></div>
        <p className="intro-copy">A live snapshot of ratings shared by Audify listeners.</p>
      </section>
      <section className="overview" aria-label="Rating overview">
        <article className="stat-card stat-featured"><span className="metric-label">Average rating</span><div className="stat-number">{average}<span className="stat-unit">/ 5</span></div><div className="rating-stars" aria-label={data?.averageRating == null ? 'No ratings yet' : average + ' out of 5 stars'}>{[1,2,3,4,5].map(star => <span key={star} aria-hidden="true" className={data?.averageRating >= star ? 'star-lit' : ''}>★</span>)}</div><span className="metric-detail">{data?.totalResponses ? number(data.totalResponses) + ' ratings received' : 'No ratings submitted yet'}</span></article>
        <article className="stat-card"><span className="metric-label">Total responses</span><strong className="stat-number">{data ? number(data.totalResponses) : '—'}</strong><span className="metric-detail">All-time submissions</span></article>
        <article className="stat-card"><span className="metric-label">Countries</span><strong className="stat-number">{data ? number(data.countryCount) : '—'}</strong><span className="metric-detail">Based on device region</span></article>
      </section>
      <div className="updated-line">Updated {updated ? lastUpdated : '—'} <span>·</span> Refreshes every 5 seconds</div>
      <div className="section-toolbar">
        <div><span className="section-kicker">Explore the data</span><h2>{rangeLabel} response breakdown</h2></div>
        <div className="filters" role="group" aria-label="Filter rating date range">
          {[{value:7,label:'7 days'},{value:30,label:'30 days'},{value:90,label:'90 days'},{value:0,label:'All time'}].map(option =>
            <button type="button" key={option.value} className={days === option.value ? 'filter active' : 'filter'} aria-pressed={days === option.value} onClick={() => setDays(option.value)}>{option.label}</button>
          )}
        </div>
      </div>
      <section className="data-grid">
        <article className="data-panel">
          <div className="panel-heading"><div><h3>Rating distribution</h3><p>How people scored their experience</p></div><span className="panel-index">01</span></div>
          {loading && !data ? <p className="empty">Loading rating totals…</p> : <Distribution rows={data?.distribution || []} total={data?.totalResponses || 0} />}
        </article>
        <article className="data-panel">
          <div className="panel-heading"><div><h3>Where ratings come from</h3><p>Country totals, not individual submissions</p></div><span className="panel-index">02</span></div>
          {loading && !data ? <p className="empty">Loading country totals…</p> : <Countries rows={data?.countries || []} total={data?.totalResponses || 0} />}
        </article>
      </section>
      <section className="data-panel activity-panel">
        <div className="panel-heading"><div><h3>Rating activity</h3><p>Daily responses over the last 30 days</p></div><span className="panel-index">03</span></div>
        {loading && !data ? <p className="empty">Loading activity…</p> : <Activity rows={data?.trend || []} />}
      </section>
      <footer className="site-footer">
        <div className="privacy-note"><span className="privacy-icon" aria-hidden="true">i</span><p><strong>Privacy by design.</strong> This page displays aggregate statistics only. Individual ratings, installation identifiers and submission records are never shown. Country is derived from a device-provided region code, not GPS.</p></div>
        <div className="footer-meta"><span>Audify community stats</span><span>{error ? error : 'Last successful update: ' + lastUpdated}</span></div>
      </footer>
    </main>
  </div>;
}
