# Schema imports spec delta

## Purpose

Let QSDL entrypoints share model declarations and compose APIs without generating unrelated declarations or routes.

## ADDED Requirements

### Requirement: Named declaration imports
QSDL SHALL accept `import { Name, Other } from "file.qsdl"` to select one or more declarations by name directly from a file. Eligible declarations are scalars, enums, bases, and types. Selected names SHALL be visible without qualification in the importing file.

#### Scenario: Select two models from a file
- **WHEN** a schema imports `{ OrderBookPriceLevelItem, OrderBookResult }` from `order_edx.qsdl`
- **THEN** it can reference those declarations by name but cannot reference their unselected sibling `Order` through that import

#### Scenario: Name is not declared in the target file
- **WHEN** a named import lists a name that the target file only imports from another file
- **THEN** QSDL reports that the name is not declared in the target file, at the import selector

### Requirement: Source-scoped model dependencies
QSDL SHALL resolve references using the visibility of the file that declares them and include the model dependencies required by selected declarations. Dependency inclusion SHALL NOT make dependency names visible to the importer through a named import. A declaration's required dependencies include types used in its fields, inheritance, and any active operation signatures or response headers.

#### Scenario: A selected base inherits an imported base
- **WHEN** an entrypoint imports `{ OrderBaseWithWallet }` and that base extends `OrderBase`, which uses `OrderStatusEnum`
- **THEN** the selected base resolves its inherited fields and enum without the entrypoint importing either dependency
- **AND** the entrypoint cannot directly reference either dependency unless it is visible through another import

#### Scenario: Headers use their operation's source scope
- **WHEN** a selected type has a nested operation whose `@headers` references a scalar visible in the declaring file but not in the entrypoint
- **THEN** generation uses the resolved scalar for the header

### Requirement: API activation follows declaration selection
A selected type SHALL include its nested API and follow the same CRUD rules as a local type. A dependency-only type SHALL supply its model without contributing nested or synthesized operations. A named import SHALL NOT select standalone API blocks or unrelated declarations, even if an unselected declaration is marked `@force-generate`.

#### Scenario: A named type includes its own routes
- **WHEN** an entrypoint imports `{ Order }` from a file that also declares a standalone API and a sibling type
- **THEN** OpenAPI contains Order's nested operations and any CRUD allowed by its directives
- **AND** neither the standalone API nor the sibling type contributes routes through that import

#### Scenario: An object field needs another model but not its API
- **WHEN** a selected `Order` has a field of type `Wallet` and Wallet is included only by reference
- **THEN** generation can use the Wallet model without adding Wallet's routes
- **AND** explicitly selecting Wallet as well adds its normal API behavior without duplicating the model

#### Scenario: A base is imported from an API fragment
- **WHEN** a WebSocket schema imports only `{ OrderBookPriceLevelItem }` from `order_edx.qsdl` and references it from a retained model
- **THEN** generation includes the referenced shape without adding Order or standalone order routes

### Requirement: Whole-file composition and identity
`import "file.qsdl"` SHALL continue to compose all declarations in the imported file, including standalone API blocks, and SHALL honor that file's import forms. Both forms SHALL use existing relative-path, `.qsdl` extension, and cycle rules. QSDL SHALL include each declaration once per canonical source file and SHALL reject conflicting names in the same resolution or assembled generation scope.

#### Scenario: Named and whole-file routes reach the same declaration
- **WHEN** a root imports `order_edx.qsdl` in full and also imports a fragment that selects `{ OrderBookPriceLevelItem }` from it
- **THEN** QSDL includes the price-level declaration once and retains the APIs selected by the whole-file import

#### Scenario: Conflicting declarations from distinct files
- **WHEN** two named imports introduce distinct declarations named `Order` into the same scope
- **THEN** validation reports a name conflict rather than choosing an import by order

### Requirement: Validation of named imports
Validation and generation SHALL enforce the same import selection and resolution rules. Syntax errors in loaded files and invalid selectors SHALL block both. Cross-declaration checks for the assembled API SHALL consider only active operations.

#### Scenario: Invalid syntax in an unselected sibling
- **WHEN** a file has a syntax error outside the declaration selected by a named import
- **THEN** validation and generation report the error in the loaded file

#### Scenario: Unselected routes do not collide with active routes
- **WHEN** a standalone API block in a named-import target declares a route also declared by the root
- **THEN** the unselected route does not cause a collision in the root API
