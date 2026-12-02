from pathlib import Path

import pytest
import yaml

from qsdl.core import generate

EXAMPLE = Path(__file__).resolve().parents[2] / "examples/05-complex/17-multifile-imports"


@pytest.mark.parametrize("entrypoint", ["schema", "orders"])
def test_scoped_imports_in_openapi_and_spring(tmp_path: Path, entrypoint: str) -> None:
    source = EXAMPLE / f"{entrypoint}.qsdl"
    openapi = tmp_path / "openapi"
    spring = tmp_path / "spring"
    generate(openapi, generator_name="openapi", input_path=source)
    generate(spring, generator_name="spring", input_path=source)
    contract = yaml.safe_load((openapi / "openapi.yaml").read_text(encoding="utf-8"))
    if entrypoint == "schema":
        assert "/orders" not in contract["paths"]
        shape = contract["components"]["schemas"]["OrderBookPriceLevelItem"]
        assert shape["required"] == ["price"]
        assert list(spring.rglob("OrderBookPriceLevelItem.java"))
        assert not list(spring.rglob("Order.java"))
        assert not list(spring.rglob("OrderApi.java"))
    else:
        assert "/orders" in contract["paths"]
        assert list(spring.rglob("OrderApi.java"))
