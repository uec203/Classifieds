import React, { useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiFetch, formatINR } from '../api';
import { useAuth } from '../AuthContext';

const CATEGORIES = [
  'Electronics', 'Vehicles', 'Property', 'Furniture',
  'Fashion & Apparel', 'Books & Education', 'Sports & Hobbies', 'Home & Garden', 'Services', 'Jobs', 'Other'
];

export const SellPage: React.FC = () => {
  const { user, showToast, setShowAuthModal } = useAuth();
  const navigate = useNavigate();

  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('Electronics');
  const [price, setPrice] = useState('');
  const [description, setDescription] = useState('');
  const [pincode, setPincode] = useState('');
  const [city, setCity] = useState('');
  const [stateName, setStateName] = useState('');
  const [area, setArea] = useState('');
  const [phone, setPhone] = useState(user?.phone || '');
  const [hidePhone, setHidePhone] = useState(false);
  const [files, setFiles] = useState<File[]>([]);
  const [gps, setGps] = useState<{ lat: number; lng: number } | null>(null);

  const [aiBusy, setAiBusy] = useState(false);
  const [aiError, setAiError] = useState('');
  const [aiPriceInfo, setAiPriceInfo] = useState<{ price: number; min: number; max: number; reason: string } | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [errorField, setErrorField] = useState('');
  const [formError, setFormError] = useState('');

  const titleRef = useRef<HTMLInputElement>(null);
  const descRef = useRef<HTMLTextAreaElement>(null);
  const priceRef = useRef<HTMLInputElement>(null);
  const pinRef = useRef<HTMLInputElement>(null);
  const phoneRef = useRef<HTMLInputElement>(null);

  const handlePincodeChange = async (val: string) => {
    const clean = val.replace(/\D/g, '').slice(0, 6);
    setPincode(clean);
    if (clean.length === 6) {
      const res = await apiFetch<any>(`/api/pincode?code=${clean}`);
      if (res.results && res.results.length > 0) {
        const match = res.results[0];
        setCity(match.district || '');
        setStateName(match.state || '');
        setArea(match.office_name || '');
      }
    }
  };

  const handleDetectGps = () => {
    if (!navigator.geolocation) {
      showToast('Geolocation not supported in this browser.', 'error');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      pos => {
        setGps({ lat: pos.coords.latitude, lng: pos.coords.longitude });
        showToast('Approximate location verified!', 'success');
      },
      () => showToast('Location permission denied. Please allow location to verify.', 'error')
    );
  };

  const handleGenerateAi = async () => {
    setAiError('');
    if (!title.trim() && files.length === 0) {
      showToast('Enter a few words in Title or upload a photo first!', 'error');
      titleRef.current?.focus();
      return;
    }
    setAiBusy(true);
    try {
      let imageBase64: string | undefined;
      let imageMime: string | undefined;
      if (files[0]) {
        imageMime = files[0].type || 'image/jpeg';
        imageBase64 = await new Promise<string>((resolve) => {
          const reader = new FileReader();
          reader.onload = () => {
            const res = typeof reader.result === 'string' ? reader.result : '';
            resolve(res.split(',')[1] || '');
          };
          reader.readAsDataURL(files[0]);
        });
      }

      const res = await apiFetch<any>('/api/ai/generate-listing', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ title, category, imageBase64, imageMime }),
      });

      if (!res.success || !res.data) {
        const msg = res.message || res.error || 'AI generation failed.';
        setAiError(msg);
        showToast(msg, 'error');
        return;
      }

      const d = res.data;
      if (d.suggested_title && title.trim().length < 5) setTitle(d.suggested_title);
      if (d.category && CATEGORIES.includes(d.category)) setCategory(d.category);
      if (d.description) setDescription(d.description);
      if (d.recommended_price) {
        setAiPriceInfo({
          price: d.recommended_price,
          min: d.price_range_min,
          max: d.price_range_max,
          reason: d.price_reasoning,
        });
        if (!price) setPrice(String(d.recommended_price));
      }
      showToast('AI generated listing details!', 'success');
    } catch (err: any) {
      const msg = err?.message || 'Network error calling AI service.';
      setAiError(msg);
      showToast(msg, 'error');
    } finally {
      setAiBusy(false);
    }
  };

  const focusError = (field: string, msg: string, ref: React.RefObject<any>) => {
    setErrorField(field);
    setFormError(msg);
    showToast(msg, 'error');
    ref.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    ref.current?.focus();
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorField('');
    setFormError('');

    if (title.trim().length < 3) return focusError('title', 'Title must be at least 3 characters.', titleRef);
    if (description.trim().length < 10) return focusError('description', 'Description must be at least 10 characters.', descRef);
    if (!price || Number(price) < 0) return focusError('price', 'Please enter a valid price in INR.', priceRef);
    if (!/^\d{6}$/.test(pincode)) return focusError('pincode', 'Please enter a valid 6-digit Indian pincode.', pinRef);
    const cleanPhone = (phone || user?.phone || '').replace(/^(\+91|91|0)/, '').replace(/\D/g, '');
    if (!/^[6-9]\d{9}$/.test(cleanPhone)) return focusError('phone', 'Please enter a valid 10-digit Indian mobile number.', phoneRef);

    setSubmitting(true);
    try {
      const fd = new FormData();
      fd.append('title', title.trim());
      fd.append('category', category);
      fd.append('price', price);
      fd.append('description', description.trim());
      fd.append('pincode', pincode);
      fd.append('city', city);
      fd.append('state', stateName);
      fd.append('area', area);
      fd.append('contact_phone', cleanPhone);
      fd.append('hide_phone', hidePhone ? '1' : '0');
      if (gps) {
        fd.append('detected_lat', String(gps.lat));
        fd.append('detected_lng', String(gps.lng));
      }
      files.forEach(f => fd.append('images', f));

      const res = await apiFetch<any>('/api/submit-listing', { method: 'POST', body: fd });
      if (res.success && res.listing?.id) {
        showToast(res.message || 'Listing published!', 'success');
        navigate(`/listing/${res.listing.id}`);
      } else {
        const msg = res.error || res.message || 'Failed to publish listing.';
        setFormError(msg);
        showToast(msg, 'error');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container" style={{ maxWidth: 760 }}>
      <div className="card" style={{ padding: 26 }}>
        <h1 style={{ margin: '0 0 6px', fontSize: 24 }}>Post a Free Listing</h1>
        <p style={{ margin: '0 0 20px', fontSize: 14, color: 'var(--text-muted)' }}>
          {user ? (
            <>Signed in as <strong>{user.name}</strong> — Permanent ads &amp; up to 15 active listings unlocked.</>
          ) : (
            <>
              Posting as Guest (Auto-deleted in 10 days, max 2 ads).{' '}
              <button type="button" onClick={() => setShowAuthModal(true)} style={{ background: 'none', border: 'none', color: 'var(--brand)', fontWeight: 700, cursor: 'pointer', padding: 0 }}>
                Sign in to make ads permanent
              </button>
            </>
          )}
        </p>

        {formError && (
          <div style={{ padding: '12px 14px', borderRadius: 10, background: '#FEF2F2', border: '1px solid #FCA5A5', color: '#991B1B', marginBottom: 16, fontWeight: 600 }}>
            ⚠️ {formError}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-group">
            <label className="form-label">Item Title *</label>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <input
                ref={titleRef}
                className={`form-control ${errorField === 'title' ? 'field-error-highlight' : ''}`}
                style={{ flex: 1, minWidth: 220 }}
                placeholder="e.g. iPhone 14 128GB Blue Mint Condition"
                value={title}
                onChange={e => setTitle(e.target.value)}
              />
              <button type="button" className="btn btn-primary" onClick={handleGenerateAi} disabled={aiBusy}>
                {aiBusy ? '✨ Generating...' : '✨ Generate with AI'}
              </button>
            </div>
            {aiError && (
              <div style={{ marginTop: 8, padding: '10px 12px', borderRadius: 8, background: '#FEF2F2', border: '1px solid #F87171', color: '#7F1D1D', fontSize: 13 }}>
                <strong>AI Error:</strong> {aiError}
              </div>
            )}
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 14 }}>
            <div className="form-group">
              <label className="form-label">Category *</label>
              <select className="form-control" value={category} onChange={e => setCategory(e.target.value)}>
                {CATEGORIES.map(c => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Price (INR ₹) *</label>
              <input
                ref={priceRef}
                type="number"
                className={`form-control ${errorField === 'price' ? 'field-error-highlight' : ''}`}
                placeholder="e.g. 25000"
                value={price}
                onChange={e => setPrice(e.target.value)}
              />
            </div>
          </div>

          {aiPriceInfo && (
            <div style={{ padding: '10px 14px', borderRadius: 10, background: 'var(--brand-light)', border: '1px solid #FED7AA', marginBottom: 16, fontSize: 13 }}>
              <strong>AI Fair Price Estimate:</strong> {formatINR(aiPriceInfo.price)} (Range: {formatINR(aiPriceInfo.min)} – {formatINR(aiPriceInfo.max)}) — {aiPriceInfo.reason}
            </div>
          )}

          <div className="form-group">
            <label className="form-label">Detailed Description *</label>
            <textarea
              ref={descRef}
              rows={4}
              className={`form-control ${errorField === 'description' ? 'field-error-highlight' : ''}`}
              placeholder="Include condition, age, bill/box availability, and accessories..."
              value={description}
              onChange={e => setDescription(e.target.value)}
            />
          </div>

          <div className="form-group">
            <label className="form-label">Photos (Up to 5)</label>
            <input
              type="file"
              accept="image/*"
              multiple
              className="form-control"
              onChange={e => setFiles(Array.from(e.target.files || []).slice(0, 5))}
            />
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: 12 }}>
            <div className="form-group">
              <label className="form-label">6-Digit Pincode *</label>
              <input
                ref={pinRef}
                className={`form-control ${errorField === 'pincode' ? 'field-error-highlight' : ''}`}
                placeholder="560038"
                maxLength={6}
                value={pincode}
                onChange={e => handlePincodeChange(e.target.value)}
              />
            </div>
            <div className="form-group">
              <label className="form-label">City *</label>
              <input className="form-control" value={city} onChange={e => setCity(e.target.value)} placeholder="Bengaluru" />
            </div>
            <div className="form-group">
              <label className="form-label">State *</label>
              <input className="form-control" value={stateName} onChange={e => setStateName(e.target.value)} placeholder="Karnataka" />
            </div>
          </div>

          <div className="form-group" style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-sm" onClick={handleDetectGps}>
              📍 {gps ? `Verified (${gps.lat.toFixed(3)}, ${gps.lng.toFixed(3)})` : 'Verify Approximate Location'}
            </button>
            <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>Only city/area &amp; distance radius are shown to buyers.</span>
          </div>

          <div className="form-group">
            <label className="form-label">Seller Mobile Number *</label>
            <input
              ref={phoneRef}
              className={`form-control ${errorField === 'phone' ? 'field-error-highlight' : ''}`}
              placeholder="9876543210"
              maxLength={10}
              value={phone}
              onChange={e => setPhone(e.target.value)}
            />
            <label style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 8, fontSize: 13 }}>
              <input type="checkbox" checked={hidePhone} onChange={e => setHidePhone(e.target.checked)} />
              Hide phone number (In-App Chat Only)
            </label>
          </div>

          <button type="submit" className="btn btn-primary" style={{ width: '100%', padding: '12px 18px', fontSize: 16 }} disabled={submitting}>
            {submitting ? 'Publishing...' : 'Publish Listing Now'}
          </button>
        </form>
      </div>
    </div>
  );
};
