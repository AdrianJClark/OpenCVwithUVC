ERROR_REPORTING = None

def init():
    return False

def terminate():
    pass

def get_current_context():
    return None

def __getattr__(name):
    if name.isupper():
        return 0
    return lambda *args, **kwargs: None
