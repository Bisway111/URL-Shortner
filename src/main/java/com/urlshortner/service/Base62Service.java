package com.urlshortner.service;

import org.springframework.stereotype.Service;

/**
 * Provides Base62 encoding/decoding for generating compact short codes.
 *
 * <p>Alphabet: 0-9 A-Z a-z  (62 characters)
 * <p>A 6-character Base62 string covers ~56 billion unique codes — plenty for
 * a URL shortener at any reasonable scale.
 */
@Service
public class Base62Service {

    private static final String ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int BASE = ALPHABET.length(); // 62

    /**
     * Encode a positive long to a Base62 string.
     *
     * @param num     the number to encode
     * @param minLen  minimum length of the resulting string (zero-padded from left with '0')
     * @return Base62-encoded string of at least {@code minLen} characters
     */
    public String encode(long num, int minLen) {
        if (num < 0) throw new IllegalArgumentException("Number must be non-negative");

        StringBuilder sb = new StringBuilder();
        long n = num;
        do {
            sb.append(ALPHABET.charAt((int) (n % BASE)));
            n /= BASE;
        } while (n > 0);

        sb.reverse();

        // Left-pad with '0' to reach minLen AFTER reversing
        while (sb.length() < minLen) {
            sb.insert(0, '0');
        }

        return sb.toString();
    }

    /**
     * Decode a Base62 string back to a long.
     *
     * @param encoded the Base62 string
     * @return the decoded long value
     */
    public long decode(String encoded) {
        long result = 0;
        for (char c : encoded.toCharArray()) {
            result = result * BASE + ALPHABET.indexOf(c);
        }
        return result;
    }
}
