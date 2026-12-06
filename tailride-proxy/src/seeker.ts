import bs58 from "bs58";

/** Mainnet is contacted only by the Worker; the Android client calls /v1/seeker. */
export const SOLANA_MAINNET_RPC_URL = "https://api.mainnet-beta.solana.com";
export const TOKEN_2022_PROGRAM_ID = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";
export const SGT_GROUP_ADDRESS = "GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te";
export const SGT_METADATA_ADDRESS = "GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te";

interface JsonRpcResponse<T> {
  result?: T;
  error?: { code?: number; message?: string };
}

interface TokenAccount {
  account?: {
    data?: {
      parsed?: {
        info?: {
          mint?: string;
          tokenAmount?: { amount?: string; uiAmount?: number | null };
        };
      };
    };
  };
}

interface MintAccount {
  data?: {
    parsed?: {
      info?: {
        extensions?: Array<{
          extension?: string;
          state?: Record<string, unknown>;
        }>;
      };
    };
  };
}

async function mainnetRpc<T>(method: string, params: unknown[]): Promise<T | null> {
  try {
    const response = await fetch(SOLANA_MAINNET_RPC_URL, {
      method: "POST",
      headers: { "content-type": "application/json", accept: "application/json" },
      body: JSON.stringify({ jsonrpc: "2.0", id: 1, method, params }),
    });
    if (!response.ok) return null;
    const payload = (await response.json()) as JsonRpcResponse<T>;
    if (payload.error) return null;
    return payload.result ?? null;
  } catch {
    // Seeker ownership is an optional perk lookup: fail closed, without surfacing an error to the user.
    return null;
  }
}

function hasPositiveTokenBalance(account: TokenAccount): boolean {
  const amount = account.account?.data?.parsed?.info?.tokenAmount;
  if (!amount) return false;
  const raw = amount.amount ?? "0";
  try {
    return BigInt(raw) > 0n || (amount.uiAmount ?? 0) > 0;
  } catch {
    return (amount.uiAmount ?? 0) > 0;
  }
}

function isSeekerGenesisMint(account: MintAccount): boolean {
  const extensions = account.data?.parsed?.info?.extensions ?? [];
  const groupMember = extensions.find((entry) => entry.extension === "tokenGroupMember");
  const metadataPointer = extensions.find((entry) => entry.extension === "metadataPointer");
  return (
    groupMember?.state?.group === SGT_GROUP_ADDRESS &&
    metadataPointer?.state?.metadataAddress === SGT_METADATA_ADDRESS
  );
}

/**
 * Free read-only ownership check through the Worker.
 * Reads Token-2022 token accounts, then checks the candidate mint extensions against the official
 * Seeker Genesis group/metadata address. No signing or transaction is ever requested.
 */
export async function holdsSeekerGenesisToken(address: string): Promise<boolean> {
  try {
    const publicKey = bs58.decode(address);
    if (publicKey.length !== 32) return false;

    const accounts = await mainnetRpc<{ value?: TokenAccount[] }>(
      "getTokenAccountsByOwner",
      [address, { programId: TOKEN_2022_PROGRAM_ID }, { encoding: "jsonParsed" }],
    );
    const mints = [
      ...new Set(
        (accounts?.value ?? [])
          .filter(hasPositiveTokenBalance)
          .map((account) => account.account?.data?.parsed?.info?.mint)
          .filter((mint): mint is string => Boolean(mint)),
      ),
    ];
    if (mints.length === 0) return false;

    // getMultipleAccounts accepts at most 100 addresses. Check every positive-balance mint,
    // including wallets with more than 25 Token-2022 assets.
    for (let offset = 0; offset < mints.length; offset += 100) {
      const batch = mints.slice(offset, offset + 100);
      const mintAccounts = await mainnetRpc<{ value?: Array<MintAccount | null> }>(
        "getMultipleAccounts",
        [batch, { encoding: "jsonParsed" }],
      );
      if (
        (mintAccounts?.value ?? []).some(
          (account) => account !== null && isSeekerGenesisMint(account),
        )
      ) {
        return true;
      }
    }
    return false;
  } catch {
    return false;
  }
}
