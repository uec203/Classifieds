import React, { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../AuthContext';
import { AuthModal } from './AuthModal';

export const Layout: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { user, logout, setShowAuthModal } = useAuth();
  const [searchParams] = useSearchParams();
  const urlQ = searchParams.get('q') || '';
  const [searchQ, setSearchQ] = useState(urlQ);
  const [dark, setDark] = useState(() => localStorage.getItem('theme') === 'dark');
  const navigate = useNavigate();

  useEffect(() => {
    setSearchQ(urlQ);
  }, [urlQ]);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light');
    localStorage.setItem('theme', dark ? 'dark' : 'light');
  }, [dark]);

  const applySearch = (rawQuery: string) => {
    const trimmed = rawQuery.trim();
    const next = new URLSearchParams(searchParams);
    if (trimmed) next.set('q', trimmed);
    else next.delete('q');
    const qs = next.toString();
    navigate(qs ? `/?${qs}` : '/');
  };

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    applySearch(searchQ);
  };

  const handleClearSearch = () => {
    setSearchQ('');
    applySearch('');
  };

  return (
    <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <header className="navbar">
        <div className="container navbar-inner">
          <Link to="/" className="brand-logo">
            <span>⚡ ReMart AI</span>
          </Link>

          <form className="nav-search" onSubmit={handleSearch}>
            <div style={{ position: 'relative', flex: 1, display: 'flex' }}>
              <input
                type="text"
                placeholder="Search iPhone, Royal Enfield, Sofa..."
                value={searchQ}
                onChange={e => setSearchQ(e.target.value)}
                style={{ width: '100%', paddingRight: searchQ ? 30 : 14 }}
              />
              {searchQ && (
                <button
                  type="button"
                  onClick={handleClearSearch}
                  aria-label="Clear search"
                  style={{
                    position: 'absolute', right: 8, top: '50%', transform: 'translateY(-50%)',
                    background: 'none', border: 'none', cursor: 'pointer', color: 'var(--text-muted)',
                    fontSize: 14, padding: '2px 4px', lineHeight: 1
                  }}
                >
                  ✕
                </button>
              )}
            </div>
            <button type="submit" className="btn btn-primary btn-sm">Search</button>
          </form>

          <nav className="nav-actions">
            <button className="btn btn-sm" onClick={() => setDark(d => !d)} title="Toggle Dark Mode">
              {dark ? '☀️' : '🌙'}
            </button>
            <Link to="/sell" className="btn btn-primary btn-sm">+ Sell Item</Link>
            {user ? (
              <>
                <Link to="/my-ads" className="btn btn-sm">My Ads</Link>
                <Link to="/inbox" className="btn btn-sm">Inbox</Link>
                <button className="btn btn-sm" onClick={logout}>Logout</button>
              </>
            ) : (
              <button className="btn btn-sm" onClick={() => setShowAuthModal(true)}>Sign In</button>
            )}
          </nav>
        </div>
      </header>

      <main style={{ flex: 1, padding: '24px 0' }}>{children}</main>

      <footer className="footer">
        <div className="container" style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 12 }}>
          <div>© {new Date().getFullYear()} ReMart AI (Java Spring Boot + React Edition) &bull; Zero Brokerage India Classifieds</div>
          <div style={{ display: 'flex', gap: 16 }}>
            <Link to="/safety">Safety</Link>
            <Link to="/terms">Terms</Link>
            <Link to="/privacy">Privacy</Link>
            <Link to="/admin">Admin Portal</Link>
          </div>
        </div>
      </footer>

      <AuthModal />
    </div>
  );
};
