import importlib.abc
import importlib.machinery
import sys
import types


class _DummyMeta(type):
    """Handles attribute access directly on the _DummyObject class."""
    def __getattr__(cls, name):
        if name == "RGBA":
            return RGBA
        return _DummyObject


class _DummyObject(metaclass=_DummyMeta):
    """Absorbs attribute access, method calls, and context managers safely."""
    def __init__(self, *args, **kwargs):
        pass

    def __call__(self, *args, **kwargs):
        return _DummyObject()

    def __getattr__(self, name):
        if name == "RGBA":
            return RGBA
        return _DummyObject()

    def __setattr__(self, name, value):
        pass

    def __enter__(self):
        return self

    def __exit__(self, *args):
        pass

    def __iter__(self):
        return iter(())

    def __bool__(self):
        return False


class _StubModule(types.ModuleType):
    """Module stub that auto-generates dummy classes/functions."""
    def __init__(self, name, is_package=False):
        super().__init__(name)
        if is_package:
            self.__path__ = []
        # Pre-populate common Pupil/pyglui symbols in __dict__ for Cython/Chaquopy
        for attr in (
                "UI_element", "Scrolling_Menu", "Growing_Menu", "Info_Text",
                "Button", "Switch", "Slider", "Selector", "Text_Input",
                "Thumb", "Hot_Key", "Color_Legend", "Shader", "Bar_Graph",
                "Line_Graph", "Synced_Graph", "FontStash", "Context",
        ):
            setattr(self, attr, _DummyObject)

    def __getattr__(self, name):
        if name == "RGBA":
            return RGBA
        return _DummyObject


class _PygluiMetaFinder(importlib.abc.MetaPathFinder, importlib.abc.Loader):
    """Intercepts pyglui imports before Chaquopy's AssetFinder."""
    def find_spec(self, fullname, path, target=None):
        if fullname == "pyglui" or fullname.startswith("pyglui."):
            is_pkg = fullname in ("pyglui", "pyglui.cygl", "pyglui.pyfontstash")
            return importlib.machinery.ModuleSpec(fullname, self, is_package=is_pkg)
        return None

    def create_module(self, spec):
        if spec.name in sys.modules and isinstance(sys.modules[spec.name], _StubModule):
            return sys.modules[spec.name]
        is_pkg = spec.submodule_search_locations is not None
        mod = _StubModule(spec.name, is_package=is_pkg)
        if spec.name in ("pyglui.cygl.utils", "pyglui.ui"):
            mod.RGBA = RGBA
        return mod

    def exec_module(self, module):
        pass


def install_pyglui_stub():
    # 1. Insert meta_path finder ahead of Chaquopy's AssetFinder
    if not any(isinstance(f, _PygluiMetaFinder) for f in sys.meta_path):
        sys.meta_path.insert(0, _PygluiMetaFinder())

    # 2. Force-populate sys.modules
    submodules = [
        ("pyglui", True),
        ("pyglui.ui", False),
        ("pyglui.cygl", True),
        ("pyglui.cygl.utils", False),
        ("pyglui.cygl.shader", False),
        ("pyglui.pyfontstash", True),
        ("pyglui.pyfontstash.fontstash", False),
        ("pyglui.graph", False),
    ]
    for mod_name, is_pkg in submodules:
        mod = _StubModule(mod_name, is_package=is_pkg)
        if mod_name in ("pyglui.cygl.utils", "pyglui.ui"):
            mod.RGBA = RGBA
        sys.modules[mod_name] = mod

    # 3. Link child modules onto parent packages
    for mod_name, _ in submodules:
        if "." in mod_name:
            parent_name, child_attr = mod_name.rsplit(".", 1)
            if parent_name in sys.modules:
                setattr(sys.modules[parent_name], child_attr, sys.modules[mod_name])

class RGBA:
    __slots__ = ("r", "g", "b", "a")

    def __init__(self, r=1.0, g=1.0, b=1.0, a=1.0):
        self.r = float(r)
        self.g = float(g)
        self.b = float(b)
        self.a = float(a)

    def __getitem__(self, idx):
        if isinstance(idx, slice):
            return (self.r, self.g, self.b, self.a)[idx]
        if idx == 0:
            return self.r
        elif idx == 1:
            return self.g
        elif idx == 2:
            return self.b
        elif idx == 3:
            return self.a
        raise IndexError()

    def __setitem__(self, idx, obj):
        if isinstance(idx, slice):
            t = [self.r, self.g, self.b, self.a]
            t[idx] = obj
            self.r, self.g, self.b, self.a = [float(x) for x in t]
        else:
            raise IndexError()

    def as_tuple(self):
        return (self.r, self.g, self.b, self.a)

    def __repr__(self):
        return f"RGBA(r={self.r}, g={self.g}, b={self.b}, a={self.a})"
