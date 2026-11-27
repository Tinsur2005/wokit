import merinDocsIcon from '@/assets/subscription/merindocs.png'
import rssIcon from '@/assets/subscription/rss.png'
import wordpressIcon from '@/assets/subscription/wordpress.png'
import haloIcon from '@/assets/subscription/halo.png'

export const SOURCE_RSS = 1
export const SOURCE_MERINDOCS = 2
export const SOURCE_WORDPRESS = 3
export const SOURCE_HALO = 4

const BRANDS = {
  [SOURCE_RSS]: { icon: rssIcon, tone: 'rss', label: 'RSS' },
  [SOURCE_MERINDOCS]: { icon: merinDocsIcon, tone: 'merin', label: 'MerinDocs' },
  [SOURCE_WORDPRESS]: { icon: wordpressIcon, tone: 'wordpress', label: 'WordPress' },
  [SOURCE_HALO]: { icon: haloIcon, tone: 'halo', label: 'Halo' }
}

export function sourceBrand(type) {
  return BRANDS[Number(type)] || BRANDS[SOURCE_RSS]
}
