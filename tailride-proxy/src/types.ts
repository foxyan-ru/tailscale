import type { Kind, Range } from "./constants";

export interface Env {
  COINGECKO_API_KEY: string;
  DB: D1Database;
  DAILY_KV: KVNamespace;
  /** Optional read-only mainnet RPC used only for Seeker Genesis Token ownership checks. */
  SOLANA_MAINNET_RPC_URL?: string;
}

export type Candle = [number, number, number, number, number];
export type VolumePoint = [number, number];

export interface PriceResponse {
  priceUsd: number;
  asOf: string;
}

export interface SeekerResponse {
  holdsSgt: boolean;
}

export interface CourseResponse {
  key: string;
  kind: Kind;
  range: Range;
  courseHash: string;
  currency: "usd";
  candles: Candle[];
  volumes: VolumePoint[];
  meta: Record<string, unknown>;
  generatedAt: string;
  onchain?: boolean;
  date?: string;
  daily?: boolean;
  mystery?: boolean;
}

export interface SearchResult {
  key: string;
  kind: Kind;
  name: string;
  symbol: string;
  logoUrl: string | null;
  marketCapRank: number | null;
  network: string | null;
  address: string | null;
  reserveUsd?: number | null;
}

export interface Market {
  id: string;
  symbol: string;
  name: string;
  image?: string;
  current_price?: number | null;
  market_cap?: number | null;
  market_cap_rank?: number | null;
  total_volume?: number | null;
  price_change_percentage_24h?: number | null;
}

export interface CoinGeckoSearchResponse {
  coins?: Array<{
    id: string;
    name: string;
    symbol: string;
    market_cap_rank?: number | null;
    thumb?: string;
    large?: string;
  }>;
}

export interface OnchainPool {
  id: string;
  type: string;
  attributes: {
    address: string;
    name: string;
    base_token_price_usd?: string;
    token_price_usd?: string;
    reserve_in_usd?: string;
    market_cap_usd?: string | null;
    fdv_usd?: string | null;
    price_change_percentage?: Record<string, string>;
    volume_usd?: Record<string, string>;
  };
  relationships?: {
    base_token?: { data?: { id?: string } };
    quote_token?: { data?: { id?: string } };
    dex?: { data?: { id?: string } };
  };
}

export interface OnchainTokenInfo {
  address: string;
  name: string;
  symbol: string;
  image_url?: string | null;
  coingecko_coin_id?: string | null;
  description?: string | null;
  gt_score?: number | null;
  gt_verified?: boolean;
  categories?: string[];
  holders?: {
    count?: number;
    distribution_percentage?: Record<string, string>;
    last_updated?: string;
  };
  mint_authority?: string | null;
  freeze_authority?: string | null;
  is_honeypot?: string | null;
  is_nsfw?: boolean;
  developer_address?: string | null;
  developer_holding_percentage?: string | null;
}

export interface OnchainHolder {
  rank: number;
  address: string;
  label: string | null;
  amount: string;
  percentage: string;
  value: string;
}
