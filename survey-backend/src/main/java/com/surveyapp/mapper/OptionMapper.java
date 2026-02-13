package com.surveyapp.mapper;

import com.surveyapp.dto.request.OptionRequest;
import com.surveyapp.dto.response.OptionResponse;
import com.surveyapp.entity.Option;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface OptionMapper {

    OptionResponse toResponse(Option option);

    List<OptionResponse> toResponseList(List<Option> options);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "question", ignore = true)
    Option toEntity(OptionRequest dto);

    List<Option> toEntityList(List<OptionRequest> dtos);
}
