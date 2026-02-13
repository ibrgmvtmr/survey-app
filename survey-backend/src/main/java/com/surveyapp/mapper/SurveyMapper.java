package com.surveyapp.mapper;

import com.surveyapp.dto.request.SurveyCreateRequest;
import com.surveyapp.dto.request.SurveyUpdateRequest;
import com.surveyapp.dto.response.SurveyDetailResponse;
import com.surveyapp.dto.response.SurveyListResponse;
import com.surveyapp.entity.Survey;
import com.surveyapp.entity.SurveyType;
import org.mapstruct.*;

@Mapper(componentModel = "spring", uses = {QuestionMapper.class})
public interface SurveyMapper {

    @Mapping(target = "questionCount", expression = "java(survey.getQuestions() != null ? survey.getQuestions().size() : 0)")
    @Mapping(target = "submissionCount", ignore = true)
    SurveyListResponse toListResponse(Survey survey);

    SurveyDetailResponse toDetailResponse(Survey survey);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", constant = "DRAFT")
    @Mapping(target = "surveyType", expression = "java(dto.surveyType() != null ? dto.surveyType() : com.surveyapp.entity.SurveyType.SURVEY)")
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "questions", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    Survey toEntity(SurveyCreateRequest dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "surveyType", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "questions", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntity(SurveyUpdateRequest dto, @MappingTarget Survey entity);
}
