import { hasSeekerGenesisToken } from "@solana-mobile/skr-genesis-token";
import { address, createSolanaRpc } from "@solana/kit";

/** Mainnet is contacted only by the Worker; the Android client calls /v1/seeker. */
export const SOLANA_MAINNET_RPC_URL = "https://api.mainnet-beta.solana.com";

/**
 * Free read-only Seeker ownership lookup. Solana Mobile's verifier decodes the raw Token-2022
 * mint data and checks both required SGT extensions. RPC failures intentionally fail closed
 * because this is an optional cosmetic unlock, not an authentication boundary.
 */
export async function holdsSeekerGenesisToken(walletAddress: string): Promise<boolean> {
  try {
    // Construct the RPC per request so each call uses the current Worker fetch implementation.
    const mainnetRpc = createSolanaRpc(SOLANA_MAINNET_RPC_URL);
    return await hasSeekerGenesisToken(mainnetRpc, address(walletAddress));
  } catch {
    return false;
  }
}
