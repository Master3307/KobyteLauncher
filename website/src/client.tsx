import { createRoot } from 'react-dom/client';
import { DownloadCard } from './components/DownloadCard';

const card = document.getElementById('download-card');
if (card) createRoot(card).render(<DownloadCard lang={document.documentElement.lang === 'de' ? 'de' : 'en'} />);
