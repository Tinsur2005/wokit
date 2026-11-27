import merinDocsIcon from '@/assets/subscription/merindocs.png'
import rssIcon from '@/assets/subscription/rss.png'
import wordpressIcon from '@/assets/subscription/wordpress.png'

export const SOURCE_RSS = 1
export const SOURCE_MERINDOCS = 2
export const SOURCE_WORDPRESS = 3

const BRANDS = {
  [SOURCE_RSS]: { icon: rssIcon, tone: 'rss', label: 'RSS' },
  [SOURCE_MERINDOCS]: { icon: merinDocsIcon, tone: 'merin', label: 'MerinDocs' },
  [SOURCE_WORDPRESS]: { icon: wordpressIcon, tone: 'wordpress', label: 'WordPress' }
}

export function sourceBrand(type) {
  return BRANDS[Number(type)] || BRANDS[SOURCE_RSS]
}
