#ifndef MANAGER_SIGN_H
#define MANAGER_SIGN_H

// Private manager (Flowers) — only this key is trusted by the kernel.
#define EXPECTED_SIZE_FLOWERS 0x02cd
#define EXPECTED_HASH_FLOWERS "0df283fac34d96d8e159ca8778dc524ec27a796f1644e377bad8ed539e371567"

typedef struct {
    unsigned size;
    const char *sha256;
} apk_sign_key_t;

#endif /* MANAGER_SIGN_H */
