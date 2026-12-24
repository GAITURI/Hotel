import pytest
from app.money import calculate_commission


def test_zero_commission_is_explicit_and_keeps_full_seller_amount():
    amount = 125_099
    commission = calculate_commission(amount, 0)
    assert commission == 0
    assert amount - commission == amount


def test_basis_point_commission_uses_integer_minor_units():
    assert calculate_commission(10_000, 750) == 750


def test_full_commission_is_valid_but_leaves_no_seller_payout():
    assert calculate_commission(1_000, 10_000) == 1_000


@pytest.mark.parametrize("amount,bps", [(0, 0), (-1, 10), (100, -1), (100, 10_001)])
def test_invalid_commission_inputs_are_rejected(amount, bps):
    with pytest.raises(ValueError):
        calculate_commission(amount, bps)
