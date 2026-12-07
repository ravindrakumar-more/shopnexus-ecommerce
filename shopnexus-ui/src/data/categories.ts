import type { Category } from '@/types';
import { DUMMY_CATALOG } from '@/services/dummyCatalog';

// Categories mirror the dummy catalog ids. When the live provider is enabled,
// categories come from productsApi.categories() instead.
export const CATEGORIES: Category[] = DUMMY_CATALOG.categories();
