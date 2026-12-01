import signal
import threading

def install_signal_compat():
    _orig_signal = signal.signal

    def _safe_signal(sig, handler):
        if threading.current_thread() is threading.main_thread():
            return _orig_signal(sig, handler)
        return None

    signal.signal = _safe_signal

# Import and run your third-party library after patching
