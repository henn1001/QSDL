# Copyright 2026 henn1001
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

"""Import rules for shared Spring Java templates."""

from qsdl import dsl

from .. import models as spring
from .. import util


def get_enum_package(enum_name: str) -> str:
    """Return the generated package for an enum referenced by a model."""
    enum = next((enum for enum in util.Store.enums if enum.source.name == enum_name), None)
    return enum.package.enum if enum else util.Store.package.enum


def _get_operation_type_imports(api_class: spring.ApiClass | spring.ServiceClass | None) -> list[str]:
    """Collect imports for types used in operation responses and body parameters."""
    if not api_class:
        return []

    imports = set()

    for op in api_class.operations:
        source = op.source
        if isinstance(source.value, dsl.Base | dsl.Object):
            response_type = util.custom_type(source.value)
            model = util.get_model_for(response_type)
            if model:
                imports.add(f"import {model.package.domain}.{response_type};")

        for argument in source.arguments:
            if argument.is_body and isinstance(argument.value, dsl.Base | dsl.Object):
                model = util.get_model_for(util.custom_type(argument.value))
                if model:
                    imports.add(f"import {model.package.domain}.{util.argument_type(argument)};")

    return list(imports)


def _get_filter_imports(api_class: spring.ApiClass | spring.ServiceClass | None) -> list[str]:
    if not api_class:
        return []

    imports = set()
    for op in api_class.operations:
        if not op.filter_name:
            continue
        model = util.get_model_for(op.filter_name)
        if model:
            imports.add(f"import {model.package.domain}.{op.filter_name};")

    return list(imports)


def _get_request_dto_imports(api_class: spring.ApiClass | spring.ServiceClass | None) -> list[str]:
    """Collect imports for request-body DTOs generated from inline write-operation parameters."""
    if not api_class:
        return []

    imports = set()
    for op in api_class.operations:
        if not op.request_dto_name:
            continue
        model = util.get_model_for(op.request_dto_name)
        if model:
            imports.add(f"import {model.package.domain}.{op.request_dto_name};")

    return list(imports)


def _get_request_imports(model_class: spring.ModelClass | None) -> list[str]:
    if not model_class:
        return []

    imports = set()

    for field in model_class.fields:
        if field.is_enum:
            imports.add(f"import {get_enum_package(field.type)}.{field.type};")
        elif (field.is_object or field.is_base) and not field.is_relation and not field.source.directive.is_read_only:
            nested = util.get_model_for(field.type)
            if nested and nested.package.domain != model_class.package.domain:
                nested_name = f"{nested.name}Request" if field.nested_type_has_request else nested.name
                imports.add(f"import {nested.package.domain}.{nested_name};")

    return list(imports)


def _get_response_imports(model_class: spring.ModelClass | None) -> list[str]:
    if not model_class:
        return []

    imports = set()

    for field in model_class.fields:
        if field.is_enum:
            imports.add(f"import {get_enum_package(field.type)}.{field.type};")
        elif (field.is_object or field.is_base) and not field.is_relation and not field.source.directive.is_write_only:
            nested = util.get_model_for(field.type)
            if nested and nested.package.domain != model_class.package.domain:
                imports.add(f"import {nested.package.domain}.{nested.name};")

    return list(imports)


def _get_mapper_imports(model_class: spring.ModelClass | None) -> list[str]:
    """Collect imports for nested base DTOs and object mappers used by a mapper."""
    if not model_class:
        return []

    imports = set()
    for mapper in model_class.mappers:
        nested = util.get_model_for(mapper.name)
        if not nested:
            continue

        if isinstance(mapper, dsl.Base):
            if nested.package.domain == model_class.package.mapper:
                continue
            imports.add(f"import {nested.package.domain}.{nested.name};")
            imports.add(f"import {nested.package.domain}.{util.request_type_name(mapper)};")
        elif isinstance(mapper, dsl.Object) and nested.package.mapper != model_class.package.mapper:
            imports.add(f"import {nested.package.mapper}.{nested.name}Mapper;")

    return list(imports)


def imports_for_template(
    template_name: str, api_class: spring.ApiClass | spring.ServiceClass | None, model_class: spring.ModelClass | None
) -> list[str | None]:
    controller = api_class if isinstance(api_class, spring.ApiClass) else None
    services = controller.services if controller else []
    service_imports = [f"import {service.package.service}.{service.model.name}Service;" for service in services]

    import_sets = {
        "Api.j2": [
            f"import {util.Store.package.model}.CursorPage;",
            f"import {util.Store.package.model}.CursorPageable;",
            *_get_filter_imports(api_class),
            *_get_request_dto_imports(api_class),
            *_get_operation_type_imports(api_class),
            "import jakarta.json.JsonMergePatch;",
            "import jakarta.validation.Valid;",
            "import java.util.List;",
            "import org.springframework.http.HttpStatus;",
            "import org.springframework.http.ResponseEntity;",
            "import org.springframework.stereotype.Controller;",
            "import org.springframework.web.bind.annotation.DeleteMapping;",
            "import org.springframework.web.bind.annotation.GetMapping;",
            "import org.springframework.web.bind.annotation.PatchMapping;",
            "import org.springframework.web.bind.annotation.PathVariable;",
            "import org.springframework.web.bind.annotation.PostMapping;",
            "import org.springframework.web.bind.annotation.PutMapping;",
            "import org.springframework.web.bind.annotation.RequestBody;",
            "import org.springframework.web.bind.annotation.RequestMapping;",
            "import tools.jackson.databind.node.ObjectNode;",
        ],
        "Controller.j2": [
            f"import {controller.package.api}.{controller.name}Api;" if controller else None,
            *service_imports,
            *(f"import {service.model.package.mapper}.{service.model.name}Mapper;" for service in services),
            f"import {util.Store.package.shared_controller}.BaseController;",
            f"import {util.Store.package.util}.JsonMergePatchUtil;",
            f"import {util.Store.package.util}.Validator;",
            f"import {util.Store.package.model}.CursorPage;",
            f"import {util.Store.package.model}.CursorPageable;",
            *_get_filter_imports(api_class),
            *_get_request_dto_imports(api_class),
            *_get_operation_type_imports(api_class),
            "import jakarta.json.JsonMergePatch;",
            "import org.springframework.http.HttpStatus;",
            "import org.springframework.http.ResponseEntity;",
            "import org.springframework.stereotype.Controller;",
            "import org.springframework.web.bind.annotation.DeleteMapping;",
            "import org.springframework.web.bind.annotation.GetMapping;",
            "import org.springframework.web.bind.annotation.PatchMapping;",
            "import org.springframework.web.bind.annotation.PathVariable;",
            "import org.springframework.web.bind.annotation.PostMapping;",
            "import org.springframework.web.bind.annotation.PutMapping;",
            "import org.springframework.web.bind.annotation.RequestBody;",
            "import org.springframework.web.bind.annotation.RequestMapping;",
            "import tools.jackson.databind.node.ObjectNode;",
            "import java.util.List;",
            "import lombok.AllArgsConstructor;",
        ],
        "Service.j2": [
            f"import {model_class.package.domain}.{model_class.name};" if model_class else None,
            f"import {model_class.package.domain}.{model_class.name}Request;" if model_class else None,
            *_get_filter_imports(api_class),
            *_get_request_dto_imports(api_class),
            f"import {util.Store.package.model}.CursorPage;",
            f"import {util.Store.package.model}.CursorPageable;",
            f"import {util.Store.package.exception}.AppException;",
            "import lombok.AllArgsConstructor;",
            "import lombok.extern.slf4j.Slf4j;",
            "import org.springframework.stereotype.Service;",
            "import java.util.Arrays;",
        ],
        "Request.j2": [
            *_get_request_imports(model_class),
            "import com.fasterxml.jackson.annotation.JsonProperty;",
            "import io.soabase.recordbuilder.core.RecordBuilder;",
            "import jakarta.validation.constraints.Max;",
            "import jakarta.validation.constraints.Min;",
            "import jakarta.validation.constraints.NotNull;",
            "import jakarta.validation.constraints.Pattern;",
            "import jakarta.validation.constraints.Size;",
            "import jakarta.validation.Valid;",
            "import java.time.LocalDate;",
            "import java.time.OffsetDateTime;",
            "import java.util.LinkedHashMap;" if model_class and model_class.is_query_filter else None,
            "import java.util.List;",
            "import java.util.Map;" if model_class and model_class.is_query_filter else None,
            "import tools.jackson.databind.node.ObjectNode;",
        ],
        "Response.j2": [
            *_get_response_imports(model_class),
            "import com.fasterxml.jackson.annotation.JsonProperty;",
            "import io.soabase.recordbuilder.core.RecordBuilder;",
            "import jakarta.validation.constraints.Max;",
            "import jakarta.validation.constraints.Min;",
            "import jakarta.validation.constraints.NotNull;",
            "import jakarta.validation.constraints.Pattern;",
            "import jakarta.validation.constraints.Size;",
            "import jakarta.validation.Valid;",
            "import java.time.LocalDate;",
            "import java.time.OffsetDateTime;",
            "import java.util.List;",
            "import tools.jackson.databind.node.ObjectNode;",
        ],
        "Mapper.j2": [
            f"import {model_class.package.domain}.{model_class.name}Request;" if model_class else None,
            f"import {model_class.package.domain}.{model_class.name};" if model_class else None,
            *_get_mapper_imports(model_class),
            "import org.mapstruct.InheritConfiguration;",
            "import org.mapstruct.Mapper;",
            "import org.mapstruct.Mapping;",
            "import org.mapstruct.MappingTarget;",
            "import org.mapstruct.ReportingPolicy;",
        ],
        "DControllerTest.j2": [
            # Model-specific imports
            f"import {util.Store.config.base_package}.TestConfiguration;",
            f"import {util.Store.config.base_package}.TestUtils;",
            f"import {util.Store.package.enum}.ErrorCode;",
            f"import {util.Store.package.util}.JsonMergePatchConverter.MediaTypeExtension;",
            f"import {util.Store.package.util}.JsonUtil;",
            f"import {util.Store.package.model}.AppError;",
            f"import {util.Store.package.model}.CursorPage;",
            *service_imports,
            *(
                f"import {service.model.package.domain}.{service.model.name}{suffix};"
                for service in services
                for suffix in ("", "Request")
            ),
            "import static org.junit.jupiter.api.Assertions.assertEquals;",
            "import static org.mockito.ArgumentMatchers.any;",
            "import static org.mockito.ArgumentMatchers.eq;",
            "import static org.mockito.Mockito.when;",
            "import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;",
            "import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;",
            "import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;",
            "import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;",
            "import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;",
            "import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;",
            "import java.util.Arrays;",
            "import org.json.JSONObject;",
            "import org.junit.jupiter.api.Test;",
            "import org.skyscreamer.jsonassert.JSONAssert;",
            "import org.springframework.beans.factory.annotation.Autowired;",
            "import org.springframework.beans.factory.annotation.Value;",
            "import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;",
            "import org.springframework.context.annotation.Import;",
            "import org.springframework.test.context.bean.override.mockito.MockitoBean;",
            "import org.springframework.http.MediaType;",
            "import org.springframework.test.web.servlet.MockMvc;",
        ],
        "BaseController.j2": [
            "import jakarta.servlet.http.HttpServletRequest;",
            "import org.springframework.beans.factory.annotation.Autowired;",
        ],
        "AppConfiguration.j2": [
            f"import {util.Store.package.util}.JsonMergePatchConverter;",
            f"import {util.Store.package.util}.JsonUtil;",
            "import com.fasterxml.jackson.annotation.JsonProperty;",
            "import java.io.IOException;",
            "import java.io.InputStream;",
            "import java.nio.charset.StandardCharsets;",
            "import java.util.List;",
            "import java.util.regex.Pattern;",
            "import org.springdoc.core.configuration.SpringDocConfiguration;",
            "import org.springdoc.core.properties.SpringDocConfigProperties;",
            "import org.springdoc.core.providers.ObjectMapperProvider;",
            "import org.springframework.beans.factory.annotation.Value;",
            "import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;",
            "import org.springframework.context.annotation.Bean;",
            "import org.springframework.context.annotation.Configuration;",
            "import org.springframework.core.MethodParameter;",
            "import org.springframework.core.io.Resource;",
            "import org.springframework.http.converter.HttpMessageConverter;",
            "import org.springframework.scheduling.annotation.EnableScheduling;",
            "import org.springframework.stereotype.Component;",
            "import org.springframework.util.StreamUtils;",
            "import org.springframework.web.bind.WebDataBinder;",
            "import org.springframework.web.bind.annotation.ControllerAdvice;",
            "import org.springframework.web.bind.annotation.InitBinder;",
            "import org.springframework.web.servlet.HandlerExceptionResolver;",
            "import org.springframework.web.servlet.ModelAndView;",
            "import org.springframework.web.servlet.config.annotation.CorsRegistry;",
            "import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;",
            "import org.springframework.web.servlet.resource.NoResourceFoundException;",
            "import org.springframework.web.util.ServletRequestPathUtils;",
            "import tools.jackson.databind.JsonNode;",
            "import tools.jackson.databind.json.JsonMapper;",
            "import tools.jackson.dataformat.yaml.YAMLMapper;",
        ],
        "ErrorCode.j2": [
            "import org.springframework.http.HttpStatus;",
        ],
        "AppException.j2": [
            f"import {util.Store.package.enum}.ErrorCode;",
            "import java.util.List;",
        ],
        "AppExceptionUtil.j2": [
            f"import {util.Store.package.enum}.ErrorCode;",
            "import org.springframework.util.function.ThrowingConsumer;",
            "import org.springframework.util.function.ThrowingSupplier;",
        ],
        "GlobalExceptionHandler.j2": [
            "import java.util.LinkedHashMap;",
            "import java.util.Map;",
            "import java.time.format.DateTimeFormatter;",
            "import jakarta.servlet.http.HttpServletResponse;",
            "import java.util.Arrays;",
            "import java.util.Set;",
            "import java.util.stream.Collectors;",
            "import org.slf4j.spi.LoggingEventBuilder;",
            "import tools.jackson.core.JacksonException;",
            "import tools.jackson.databind.exc.InvalidFormatException;",
            "import tools.jackson.databind.exc.MismatchedInputException;",
            f"import {util.Store.package.enum}.ErrorCode;",
            f"import {util.Store.package.model}.AppError;",
            f"import {util.Store.package.model}.AppErrorBuilder;",
            f"import {util.Store.package.util}.TimeUtil;",
            "import lombok.extern.slf4j.Slf4j;",
            "import org.springframework.http.HttpHeaders;",
            "import org.springframework.http.HttpStatus;",
            "import org.springframework.http.HttpStatusCode;",
            "import org.springframework.http.ResponseEntity;",
            "import org.springframework.http.converter.HttpMessageNotReadableException;",
            "import org.springframework.validation.FieldError;",
            "import org.springframework.validation.ObjectError;",
            "import org.springframework.web.bind.MethodArgumentNotValidException;",
            "import org.springframework.web.bind.annotation.ControllerAdvice;",
            "import org.springframework.web.bind.annotation.ExceptionHandler;",
            "import org.springframework.web.context.request.ServletWebRequest;",
            "import org.springframework.web.context.request.WebRequest;",
            "import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;",
            "import jakarta.servlet.http.HttpServletRequest;",
            "import java.util.ArrayList;",
            "import java.util.List;",
        ],
        "AppError.j2": [
            f"import {util.Store.package.util}.TimeUtil;",
            "import com.fasterxml.jackson.annotation.JsonProperty;",
            "import io.soabase.recordbuilder.core.RecordBuilder;",
            "import java.time.OffsetDateTime;",
            "import java.util.List;",
        ],
        "Validator.j2": [
            f"import {util.Store.package.enum}.ErrorCode;",
            f"import {util.Store.package.exception}.AppException;",
            "import jakarta.validation.ConstraintViolation;",
            "import jakarta.validation.Validation;",
            "import java.util.ArrayList;",
            "import java.util.Arrays;",
            "import java.util.List;",
            "import java.util.Objects;",
            "import java.util.Set;",
            "import java.util.stream.Collectors;",
        ],
    }
    return import_sets.get(template_name, [])
