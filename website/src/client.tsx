import { createRoot } from 'react-dom/client';
import { DownloadCard } from './components/DownloadCard';

const manager = document.getElementById('manager');
if (manager) import('./manager/Manager').then(({ Manager }) => createRoot(manager).render(<Manager />));

const card = document.getElementById('download-card');
if (card) createRoot(card).render(<DownloadCard lang={document.documentElement.lang === 'de' ? 'de' : 'en'} />);
