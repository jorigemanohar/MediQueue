import { useTranslation } from '../context/PreferencesContext.jsx';

export default function SkipLink() {
  const t = useTranslation();

  const handleClick = (event) => {
    const target = document.getElementById('main-content');
    if (!target) {
      return;
    }
    event.preventDefault();
    target.focus();
    target.scrollIntoView({ block: 'start' });
  };

  return (
    <a href="#main-content" className="skip-link" onClick={handleClick}>
      {t('common.skipToContent')}
    </a>
  );
}
