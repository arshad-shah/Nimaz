from check_store_listing import play_length, problems


def test_emoji_outside_the_bmp_count_twice_like_play():
    assert play_length("abc") == 3
    assert play_length("🕌") == 2
    assert play_length("━") == 1


def test_the_repository_listing_is_within_limits():
    assert problems() == []
