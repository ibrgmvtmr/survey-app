package com.surveyapp.mapper;

import com.surveyapp.dto.request.QuestionCreateRequest;
import com.surveyapp.dto.response.QuestionResponse;
import com.surveyapp.entity.Question;
import org.mapstruct.*;

import java.util.Collection;
import java.util.List;

@Mapper(componentModel = "spring", uses = {OptionMapper.class})
public interface QuestionMapper {

    QuestionResponse toResponse(Question question);

    List<QuestionResponse> toResponseList(Collection<Question> questions);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "survey", ignore = true)
    Question toEntity(QuestionCreateRequest dto);
}
