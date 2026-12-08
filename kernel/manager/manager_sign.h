#ifndef MANAGER_SIGN_H
#define MANAGER_SIGN_H

// Private manager (Flowers) — only this key is trusted by the kernel.
#define EXPECTED_SIZE_FLOWERS 0x0376
#define EXPECTED_HASH_FLOWERS "cd582d8ed36abb1eca2c9b6cb4560495558e6c9bee8dafadad26cc3d78a62799"

typedef struct {
    unsigned size;
    const char *sha256;
} apk_sign_key_t;

#endif /* MANAGER_SIGN_H */
