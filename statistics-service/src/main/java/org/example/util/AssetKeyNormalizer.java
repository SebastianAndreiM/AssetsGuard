package org.example.util;

import org.springframework.stereotype.Component;

@Component
public class AssetKeyNormalizer {

    /**
     * Normalizes an asset key by:
     * - Trimming whitespace
     * - Converting to lowercase
     * - Removing all spaces
     * - Removing special characters (keeping only alphanumeric)
     * 
     * Examples:
     * - "BTC" → "btc"
     * - "Bitcoin" → "bitcoin"
     * - "  BiTcOiN " → "bitcoin"
     * - "Ethereum (ETH)" → "ethereumeth"
     */
    public String normalize(String assetKey) {
        if (assetKey == null) {
            throw new IllegalArgumentException("Asset key cannot be null");
        }
        
        return assetKey
                .trim()
                .toLowerCase()
                .replaceAll("\\s+", "")  // Remove all spaces
                .replaceAll("[^a-z0-9]", "");  // Remove special characters, keep only alphanumeric
    }
}
