import React from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './AuthContext';
import { Layout } from './components/Layout';
import { HomePage } from './pages/HomePage';
import { ListingDetailPage } from './pages/ListingDetailPage';
import { SellPage } from './pages/SellPage';
import { MyAdsPage } from './pages/MyAdsPage';
import { InboxPage } from './pages/InboxPage';
import { ModerationPage } from './pages/ModerationPage';
import { NotFoundPage, PrivacyPage, SafetyPage, TermsPage } from './pages/StaticPages';

export const App: React.FC = () => {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Layout>
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/listing/:id" element={<ListingDetailPage />} />
            <Route path="/sell" element={<SellPage />} />
            <Route path="/my-ads" element={<MyAdsPage />} />
            <Route path="/inbox" element={<InboxPage />} />
            <Route path="/admin" element={<ModerationPage />} />
            <Route path="/safety" element={<SafetyPage />} />
            <Route path="/terms" element={<TermsPage />} />
            <Route path="/privacy" element={<PrivacyPage />} />
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </Layout>
      </BrowserRouter>
    </AuthProvider>
  );
};

export default App;
