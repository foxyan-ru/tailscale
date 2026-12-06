package app.tailride.wallet

/**
 * Solana Mobile & Seeker Genesis Token (SGT) constants.
 *
 * Official Solana Mobile SGT documentation:
 * https://docs.solanamobile.com/marketing/engaging-seeker-users
 */
object SeekerConstants {
  // Seeker Genesis Token (Token-2022 NFT with Metadata Pointer & Token Group Member extensions).
  // Verified against https://docs.solanamobile.com/marketing/engaging-seeker-users
  const val SGT_GROUP_ADDRESS = "GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te"
  const val SGT_METADATA_ADDRESS = "GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te"

  // Solana SPL Token-2022 (Token Extensions) program ID.
  const val TOKEN_2022_PROGRAM_ID = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"

  // Solana SPL Memo Program v2 ID.
  const val MEMO_PROGRAM_ID = "MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr"

  // MWA 2.0 CAIP-2 chain identifiers.
  const val CLUSTER_DEVNET = "solana:devnet"
  const val CLUSTER_MAINNET = "solana:mainnet"

  // Public RPC endpoints (devnet for app writes / Memo receipt; mainnet ONLY for read-only SGT check).
  const val RPC_DEVNET_URL = "https://api.devnet.solana.com"
  const val RPC_MAINNET_URL = "https://api.mainnet-beta.solana.com"

  // MWA dApp ConnectionIdentity metadata.
  const val IDENTITY_URI = "https://tailride.app"
  const val IDENTITY_ICON_PATH = "favicon.ico"
  const val IDENTITY_NAME = "Tailride"
  const val SIWS_DOMAIN = "tailride.app"
  const val SIWS_STATEMENT = "Sign in to Tailride"
}
