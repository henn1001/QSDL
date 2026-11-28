"""Assemble Java imports from shared and persistence-specific rules."""

from collections.abc import Callable, Sequence

from .. import models as spring
from . import shared


def generate_imports_for_template(
    template_name: str,
    api_or_model: spring.ApiClass | spring.ModelClass | None,
    *,
    backend_imports: Callable[[str, spring.ApiClass | None, spring.ModelClass | None], Sequence[str | None]],
) -> list[str]:
    api_class: spring.ApiClass | None = None
    model_class: spring.ModelClass | None = None

    if api_or_model and isinstance(api_or_model, spring.ApiClass):
        api_class = api_or_model
    if api_or_model and isinstance(api_or_model, spring.ModelClass):
        model_class = api_or_model
    elif api_class and api_class.model:
        model_class = api_class.model

    imports = [
        *shared.imports_for_template(template_name, api_class, model_class),
        *backend_imports(template_name, api_class, model_class),
    ]

    # Filter out None values and separate static imports from regular imports
    all_imports = [imp for imp in imports if imp]
    static_imports = sorted({imp for imp in all_imports if imp.startswith("import static ")})
    regular_imports = sorted({imp for imp in all_imports if not imp.startswith("import static ")})

    # Combine with blank line separator if both groups exist
    if static_imports and regular_imports:
        return static_imports + [""] + regular_imports
    elif static_imports:
        return static_imports
    else:
        return regular_imports
