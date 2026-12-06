# Tasks

## 1. Separate controller routing from CRUD service ownership

- [x] 1.1 Plan services from the original APIs by `domain_object` before merging controllers. Render service classes and Hibernate service tests from those groups; bind each controller operation and MVC test to its own service. Extend `tests/functional/generators/spring/test_packaging.py` to verify one Pet controller, two correctly wired services, both declaration orders, and preservation of Dog's API-level service package.
- [x] 1.2 Resolve PATCH reads and mapper calls within the owning service, preserving parent scope and keeping internal reads out of the endpoint list. Add a shared-controller database-free UPDATE-only regression that verifies the generated project compiles and no Dog item GET appears in Java or OpenAPI. Run the existing scoped `tests/e2e/c5_relations/test_update_only.py` cases.
- [x] 1.3 Document in `docs/generators/spring/README.md` that `@spring-controller` also groups generated CRUD endpoints and does not move their services. Check the documented behavior against the Pet/Dog packaging regression.

## 2. Verify the generated applications

- [x] 2.1 Regenerate the Pet/Dog example into clean temporary output for Hibernate and database-free Spring, review the service wiring and HTTP/OpenAPI parity, and run scoped Maven tests for the affected generated controllers and Hibernate services.
