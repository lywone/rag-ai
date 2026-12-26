from app.common.sse import format_sse


def test_format_sse_preserves_unicode() -> None:
    event = format_sse({"type": "answer_delta", "content": "你好"})

    assert event.startswith("event: answer_delta\n")
    assert '"content":"你好"' in event
    assert event.endswith("\n\n")
