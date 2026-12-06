export const CG_BASE = "https://pro-api.coingecko.com/api/v3";
export const JUP_BASE = "https://api.jup.ag/swap/v2";
export const ATTRIBUTION = "Powered by CoinGecko API";
export const ONCHAIN_ATTRIBUTION = "On-chain data provided by GeckoTerminal";

export const RANGES = ["7d", "30d", "90d", "1y", "max"] as const;
export type Range = (typeof RANGES)[number];

export const RANGE_DAYS: Record<Range, string> = {
  "7d": "7",
  "30d": "30",
  "90d": "90",
  "1y": "365",
  max: "max",
};

export const KINDS = ["coin", "onchain", "stock", "commodity"] as const;
export type Kind = (typeof KINDS)[number];

export const FEATURED_KEYS = [
  "coin:bitcoin",
  "coin:ethereum",
  "coin:solana",
  "coin:tesla-xstock",
  "coin:pax-gold",
  "coin:dogecoin",
] as const;

export const CURATED_KEYS = [
  "coin:bitcoin",
  "coin:ethereum",
  "coin:tether",
  "coin:binancecoin",
  "coin:solana",
  "coin:usd-coin",
  "coin:ripple",
  "coin:dogecoin",
  "coin:cardano",
  "coin:avalanche-2",
  "coin:tron",
  "coin:chainlink",
  "coin:polkadot",
  "coin:litecoin",
  "coin:bitcoin-cash",
  "coin:uniswap",
  "coin:stellar",
  "coin:cosmos",
  "coin:near",
  "coin:aptos",
  "coin:arbitrum",
  "coin:optimism",
  "coin:sui",
  "coin:sei-network",
  "coin:celestia",
  "coin:injective-protocol",
  "coin:hedera-hashgraph",
  "coin:internet-computer",
  "coin:filecoin",
  "coin:vechain",
  "coin:algorand",
  "coin:kaspa",
  "coin:monero",
  "coin:aave",
  "coin:curve-dao-token",
  "coin:the-graph",
  "coin:jupiter-exchange-solana",
  "coin:raydium",
  "coin:pyth-network",
  "coin:jito-governance-token",
  "coin:bittensor",
  "coin:render-token",
  "coin:fetch-ai",
  "coin:the-sandbox",
  "coin:decentraland",
  "coin:pepe",
  "coin:bonk",
  "coin:pax-gold",
  "coin:tether-gold",
  "coin:kinesis-gold",
  "coin:tesla-xstock",
  "coin:apple-xstock",
  "coin:nvidia-xstock",
  "coin:microsoft-xstock",
  "coin:sp500-xstock",
  "coin:terra-luna",
  "coin:terrausd",
  "coin:ftx-token",
  "coin:celsius-degree-token",
  "coin:serum",
] as const;

export const COMMODITY_IDS = new Set(["pax-gold", "tether-gold", "kinesis-gold"]);
export const STOCK_NAME_RE = /(xstock|tokenized stock|tokenized stocks|ondo tokenized|bstocks|astocks?|rstocks?)/i;

export const SOL_MINT = "So11111111111111111111111111111111111111112";
export const USDC_MINT = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v";
export const SOLANA_NETWORK = "solana";
export const BASE58_RE = /^[1-9A-HJ-NP-Za-km-z]{32,44}$/;
export const SOLANA_RPC_FALLBACK = "https://api.mainnet-beta.solana.com";
export const COURSE_HASH_RE = /^[a-f0-9]{64}$/i;
export const COIN_ID_RE = /^[a-z0-9][a-z0-9-]{0,127}$/;

export const SEARCH_TTL_SECONDS = 300;
export const COURSE_TTL_SECONDS = 900;
export const FEATURED_TTL_SECONDS = 900;
export const DAILY_TTL_SECONDS = 172800;
export const MARKET_TTL_SECONDS = 300;
export const PRICE_TTL_SECONDS = 30;
export const SEEKER_TTL_SECONDS = 600;
export const ONCHAIN_INFO_TTL_SECONDS = 600;
export const ONCHAIN_POOLS_TTL_SECONDS = 300;
export const ONCHAIN_HOLDERS_TTL_SECONDS = 900;
export const ONCHAIN_TRENDING_TTL_SECONDS = 600;

export const MAX_CANDLES = 1000;
export const MAX_BODY_BYTES = 16_384;
export const RATE_LIMIT_MAX = 60;
export const RATE_LIMIT_WINDOW_MS = 60_000;
export const DAILY_RANGE: Range = "30d";
export const DAILY_MAX_TRENDING = 20;
export const RIDE_MAX_AGE_SECONDS = 600;

export function classifyCoin(id: string, name: string): Kind {
  if (COMMODITY_IDS.has(id)) return "commodity";
  if (id.endsWith("-xstock") || STOCK_NAME_RE.test(name)) return "stock";
  return "coin";
}
