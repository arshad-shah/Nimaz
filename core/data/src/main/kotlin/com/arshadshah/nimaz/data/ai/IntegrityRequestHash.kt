package com.arshadshah.nimaz.data.ai

import java.security.MessageDigest
import java.util.Base64

/**
 * The Play Integrity request hash for one Worker call (#708): base64url, unpadded, of SHA-256
 * over `capability \n deviceId \n question`.
 *
 * Passed to `setRequestHash`, it is sealed inside the token, and the Worker recomputes it from the
 * envelope it receives (`requestHashFor` in `worker/src/middleware/integrity.ts`). A token is then
 * good for the one question it was requested for: replaying a captured token with a different
 * question fails, where before one token answered anything. `deviceId` is a fresh UUID per call,
 * so the same question asked twice still gets two different hashes.
 *
 * Both sides pin the same vector in their tests; change one and the other's test fails.
 */
internal fun integrityRequestHash(capability: String, deviceId: String, question: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest("$capability\n$deviceId\n$question".toByteArray(Charsets.UTF_8))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}
