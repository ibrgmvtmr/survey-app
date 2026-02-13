package com.surveyapp.mapper;

import com.surveyapp.dto.response.AnswerResponse;
import com.surveyapp.dto.response.OptionResponse;
import com.surveyapp.dto.response.SubmissionResponse;
import com.surveyapp.dto.response.SubmissionSummaryResponse;
import com.surveyapp.entity.Answer;
import com.surveyapp.entity.Option;
import com.surveyapp.entity.Submission;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.Set;

@Mapper(componentModel = "spring")
public interface SubmissionMapper {

    @Mapping(target = "surveyId", source = "survey.id")
    @Mapping(target = "surveyTitle", source = "survey.title")
    @Mapping(target = "username", source = "user.username")
    @Mapping(target = "userEmail", source = "user.email")
    SubmissionResponse toResponse(Submission submission);

    @Mapping(target = "surveyId", source = "survey.id")
    @Mapping(target = "surveyTitle", source = "survey.title")
    SubmissionSummaryResponse toSummaryResponse(Submission submission);

    @Mapping(target = "questionId", source = "question.id")
    @Mapping(target = "questionText", source = "question.text")
    AnswerResponse toAnswerResponse(Answer answer);

    List<AnswerResponse> toAnswerResponseList(List<Answer> answers);

    OptionResponse optionToResponse(Option option);

    List<OptionResponse> optionsToResponseList(Set<Option> options);
}
