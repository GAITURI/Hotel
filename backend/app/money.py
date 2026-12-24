def calculate_commission(amount_minor: int, commission_bps: int) -> int:
    if amount_minor <= 0:
        raise ValueError("amount must be positive")
    if commission_bps < 0 or commission_bps > 10_000:
        raise ValueError("commission basis points must be between 0 and 10000")
    return (amount_minor * commission_bps) // 10_000
