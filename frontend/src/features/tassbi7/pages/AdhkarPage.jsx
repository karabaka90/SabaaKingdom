import { useSearchParams } from 'react-router-dom';
import AdhkarCollection from '../components/AdhkarCollection.jsx';
import AdhkarReader from '../components/AdhkarReader.jsx';
import { getCategory } from '../data/adhkarCollection.js';
import { useProfile } from '../Tassbi7Context.jsx';

/** Onglet Adhkar : catégories puis lecteur. La catégorie est portée par l'URL (?c=morning) pour les raccourcis. */
export default function AdhkarPage() {
  const [params, setParams] = useSearchParams();
  const [profile] = useProfile();
  const categoryId = params.get('c');

  if (categoryId && getCategory(categoryId)) {
    return <AdhkarReader categoryId={categoryId} vibrateEnabled={profile.vibrate} onBack={() => setParams({})} />;
  }
  return <AdhkarCollection onSelect={(id) => setParams({ c: id })} />;
}
