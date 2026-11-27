import { useEffect } from 'react';

const SITE = 'WNBA Stats';

/** Sets the tab title for the current page ("Stats · WNBA Stats"). */
export function useDocumentTitle(title: string | undefined) {
  useEffect(() => {
    document.title = title ? `${title} · ${SITE}` : SITE;
  }, [title]);
}
