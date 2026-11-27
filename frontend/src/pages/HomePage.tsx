import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { apiFetch, formatINR, timeAgo } from '../api';

const CATEGORIES = [
  'All', 'Electronics', 'Vehicles', 'Property', 'Furniture',
  'Fashion & Apparel', 'Books & Education', 'Sports & Hobbies', 'Home & Garden', 'Services', 'Other'
];

export const HomePage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const [listings, setListings] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [aiInfo, setAiInfo] = useState<{ status?: string; engine?: string; summary?: string; error?: string } | null>(null);
  const [stateFilter, setStateFilter] = useState(searchParams.get('state') || '');
  const [kmRadius, setKmRadius] = useState(searchParams.get('km') || '');
  const [coords, setCoords] = useState<{ lat: number; lng: number } | null>(null);

  const q = searchParams.get('q') || '';
  const cat = searchParams.get('cat') || 'All';

  const fetchListings = async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams();
      if (q) params.set('q', q);
      if (cat && cat !== 'All') params.set('cat', cat);
      if (stateFilter) params.set('state', stateFilter);
      if (coords) {
        params.set('lat', String(coords.lat));
        params.set('lng', String(coords.lng));
        if (kmRadius) params.set('km', kmRadius);
      }
      const res = await apiFetch<{
        success: boolean;
        listings: any[];
        ai_status?: string;
        ai_engine?: string;
        ai_summary?: string;
        ai_error?: string;
      }>(`/api/listings?${params.toString()}`);
      setListings(res.listings || []);
      if (q && res.ai_status) {
        setAiInfo({
          status: res.ai_status,
          engine: res.ai_engine,
          summary: res.ai_summary,
          error: res.ai_error,
        });
      } else {
        setAiInfo(null);
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchListings();
  }, [q, cat, stateFilter, kmRadius, coords]);

  const handleNearMe = () => {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition(pos => {
      setCoords({ lat: pos.coords.latitude, lng: pos.coords.longitude });
      if (!kmRadius) setKmRadius('25');
    });
  };

  return (
    <div className="container">
      {/* Hero */}
      <section className="card" style={{
        padding: '28px 24px', marginBottom: 22,
        background: 'linear-gradient(135deg, #FF6B00 0%, #EA580C 60%, #C2410C 100%)',
        color: '#FFF', border: 'none'
      }}>
        <h1 style={{ margin: '0 0 8px', fontSize: 28, fontWeight: 800 }}>
          India&apos;s AI-Powered P2P Classifieds
        </h1>
        <p style={{ margin: '0 0 16px', opacity: 0.92, maxWidth: 620 }}>
          Buy &amp; sell used electronics, bikes, furniture, and more directly with local buyers. Zero brokerage, instant AI listing generator, and automated safety moderation.
        </p>
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <Link to="/sell" className="btn" style={{ background: '#FFF', color: '#C2410C', border: 'none' }}>
            ✨ Post Free Ad with AI
          </Link>
          <button className="btn" style={{ background: 'rgba(255,255,255,0.18)', color: '#FFF', borderColor: 'rgba(255,255,255,0.35)' }} onClick={handleNearMe}>
            📍 {coords ? 'Near Me Active' : 'Find Ads Near Me'}
          </button>
        </div>
      </section>

      {/* Filters */}
      <div style={{ display: 'flex', gap: 8, overflowX: 'auto', paddingBottom: 10, marginBottom: 16 }}>
        {CATEGORIES.map(c => (
          <button
            key={c}
            className={`btn btn-sm ${cat === c ? 'btn-primary' : ''}`}
            onClick={() => {
              const next = new URLSearchParams(searchParams);
              if (c === 'All') next.delete('cat');
              else next.set('cat', c);
              setSearchParams(next);
            }}
          >
            {c}
          </button>
        ))}
      </div>

      <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', marginBottom: 20, alignItems: 'center' }}>
        <select className="form-control" style={{ width: 'auto', minWidth: 160 }} value={stateFilter} onChange={e => setStateFilter(e.target.value)}>
          <option value="">All India States</option>
          <option value="Karnataka">Karnataka</option>
          <option value="Maharashtra">Maharashtra</option>
          <option value="Delhi">Delhi</option>
          <option value="Telangana">Telangana</option>
          <option value="Tamil Nadu">Tamil Nadu</option>
          <option value="Uttar Pradesh">Uttar Pradesh</option>
          <option value="Gujarat">Gujarat</option>
          <option value="West Bengal">West Bengal</option>
        </select>
        {coords && (
          <select className="form-control" style={{ width: 'auto' }} value={kmRadius} onChange={e => setKmRadius(e.target.value)}>
            <option value="">Any Distance</option>
            <option value="10">Within 10 km</option>
            <option value="25">Within 25 km</option>
            <option value="50">Within 50 km</option>
            <option value="100">Within 100 km</option>
          </select>
        )}
        {q && (
          <span className="pill" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, background: 'var(--brand-light)', color: 'var(--brand)', fontWeight: 600 }}>
            Search: &ldquo;{q}&rdquo;
            <button
              type="button"
              onClick={() => {
                const next = new URLSearchParams(searchParams);
                next.delete('q');
                setSearchParams(next);
              }}
              style={{ background: 'none', border: 'none', cursor: 'pointer', color: 'inherit', fontWeight: 700, padding: 0, lineHeight: 1 }}
              aria-label="Clear search filter"
            >
              ✕
            </button>
          </span>
        )}
        <span style={{ marginLeft: 'auto', fontSize: 13, color: 'var(--text-muted)' }}>
          {listings.length} active listing{listings.length === 1 ? '' : 's'}
        </span>
      </div>

      {q && aiInfo?.status === 'ERROR' && aiInfo.error && (
        <div className="card" style={{
          padding: '12px 16px', marginBottom: 16,
          background: '#FEF2F2', borderColor: '#FECACA', color: '#991B1B',
          display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12, fontSize: 13
        }}>
          <span>⚠️ <strong>AI Search unavailable:</strong> {aiInfo.error} (Showing database results below.)</span>
        </div>
      )}

      {q && aiInfo?.status === 'OK' && aiInfo.summary && (
        <div className="card" style={{
          padding: '10px 16px', marginBottom: 16,
          background: 'var(--brand-light)', borderColor: 'var(--brand)', color: 'var(--text-main)',
          display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12, fontSize: 13
        }}>
          <span>✨ <strong>AI Search:</strong> {aiInfo.summary}</span>
          {aiInfo.engine && <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>{aiInfo.engine}</span>}
        </div>
      )}

      {loading ? (
        <div style={{ padding: 40, textAlign: 'center', color: 'var(--text-muted)' }}>Loading marketplace listings...</div>
      ) : listings.length === 0 ? (
        <div className="card" style={{ padding: 40, textAlign: 'center' }}>
          <h3>No listings match your filter</h3>
          <p style={{ color: 'var(--text-muted)' }}>Try clearing filters or be the first to post an ad in this category.</p>
          <div style={{ display: 'flex', gap: 10, justifyContent: 'center', flexWrap: 'wrap' }}>
            {(q || cat !== 'All' || stateFilter || coords) && (
              <button
                type="button"
                className="btn"
                onClick={() => {
                  setStateFilter('');
                  setKmRadius('');
                  setCoords(null);
                  setSearchParams({});
                }}
              >
                Clear All Filters
              </button>
            )}
            <Link to="/sell" className="btn btn-primary">+ Post Ad Now</Link>
          </div>
        </div>
      ) : (
        <div className="listings-grid">
          {listings.map(item => (
            <Link key={item.id} to={`/listing/${item.id}`} className="listing-card">
              <div className="listing-thumb">
                <img src={item.image_url || 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=600&q=80'} alt={item.title} />
                <div className="badge-row">
                  {item.category && <span className="pill">{item.category}</span>}
                </div>
              </div>
              <div className="listing-body">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <span className="listing-price">{formatINR(item.price)}</span>
                  {item.distKm != null ? (
                    <span className="pill pill-verified">📍 {item.distKm} km</span>
                  ) : item.seller_verified ? (
                    <span className="pill pill-verified">✓ Verified</span>
                  ) : null}
                </div>
                <h3 className="listing-title">{item.title}</h3>
                <div className="listing-meta">
                  <span>📍 {item.city}, {item.state}</span>
                  <span>{timeAgo(item.created_at)}</span>
                </div>
              </div>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
};
