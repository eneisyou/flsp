// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'resume_models.dart';

// **************************************************************************
// JsonSerializableGenerator
// **************************************************************************

_ProfileDto _$ProfileDtoFromJson(Map<String, dynamic> json) => _ProfileDto(
  id: (json['id'] as num).toInt(),
  fullName: json['full_name'] as String,
  headline: json['headline'] as String,
  bio: json['bio'] as String? ?? '',
  location: json['location'] as String? ?? '',
  email: json['email'] as String? ?? '',
  githubUrl: json['github_url'] as String?,
  avatarModelUrl: json['avatar_model_url'] as String?,
  openToWork: json['open_to_work'] as bool? ?? true,
);

Map<String, dynamic> _$ProfileDtoToJson(_ProfileDto instance) =>
    <String, dynamic>{
      'id': instance.id,
      'full_name': instance.fullName,
      'headline': instance.headline,
      'bio': instance.bio,
      'location': instance.location,
      'email': instance.email,
      'github_url': instance.githubUrl,
      'avatar_model_url': instance.avatarModelUrl,
      'open_to_work': instance.openToWork,
    };

_ExperienceDto _$ExperienceDtoFromJson(Map<String, dynamic> json) =>
    _ExperienceDto(
      id: (json['id'] as num).toInt(),
      period: json['period'] as String,
      organization: json['organization'] as String,
      role: json['role'] as String,
      icon: json['icon'] as String? ?? 'work',
      highlights:
          (json['highlights'] as List<dynamic>?)
              ?.map((e) => e as String)
              .toList() ??
          const <String>[],
      cameraPreset: json['camera_preset'] as String? ?? 'closeup_left',
      displayOrder: (json['display_order'] as num?)?.toInt() ?? 0,
    );

Map<String, dynamic> _$ExperienceDtoToJson(_ExperienceDto instance) =>
    <String, dynamic>{
      'id': instance.id,
      'period': instance.period,
      'organization': instance.organization,
      'role': instance.role,
      'icon': instance.icon,
      'highlights': instance.highlights,
      'camera_preset': instance.cameraPreset,
      'display_order': instance.displayOrder,
    };

_SkillDto _$SkillDtoFromJson(Map<String, dynamic> json) => _SkillDto(
  id: (json['id'] as num).toInt(),
  category: json['category'] as String,
  name: json['name'] as String,
  proficiency: (json['proficiency'] as num).toInt(),
  summary: json['summary'] as String? ?? '',
  displayOrder: (json['display_order'] as num?)?.toInt() ?? 0,
);

Map<String, dynamic> _$SkillDtoToJson(_SkillDto instance) => <String, dynamic>{
  'id': instance.id,
  'category': instance.category,
  'name': instance.name,
  'proficiency': instance.proficiency,
  'summary': instance.summary,
  'display_order': instance.displayOrder,
};

_SkillCategoryStatDto _$SkillCategoryStatDtoFromJson(
  Map<String, dynamic> json,
) => _SkillCategoryStatDto(
  category: json['category'] as String,
  skillCount: (json['skill_count'] as num?)?.toInt() ?? 0,
  avgProficiency: (json['avg_proficiency'] as num?)?.toDouble() ?? 0.0,
  maxProficiency: (json['max_proficiency'] as num?)?.toInt() ?? 0,
);

Map<String, dynamic> _$SkillCategoryStatDtoToJson(
  _SkillCategoryStatDto instance,
) => <String, dynamic>{
  'category': instance.category,
  'skill_count': instance.skillCount,
  'avg_proficiency': instance.avgProficiency,
  'max_proficiency': instance.maxProficiency,
};

_ResumeAnalyticsDto _$ResumeAnalyticsDtoFromJson(Map<String, dynamic> json) =>
    _ResumeAnalyticsDto(
      totalSkills: (json['total_skills'] as num?)?.toInt() ?? 0,
      totalProjects: (json['total_projects'] as num?)?.toInt() ?? 0,
      highlightedProjects: (json['highlighted_projects'] as num?)?.toInt() ?? 0,
      categoryStats:
          (json['category_stats'] as List<dynamic>?)
              ?.map(
                (e) => SkillCategoryStatDto.fromJson(e as Map<String, dynamic>),
              )
              .toList() ??
          const <SkillCategoryStatDto>[],
    );

Map<String, dynamic> _$ResumeAnalyticsDtoToJson(_ResumeAnalyticsDto instance) =>
    <String, dynamic>{
      'total_skills': instance.totalSkills,
      'total_projects': instance.totalProjects,
      'highlighted_projects': instance.highlightedProjects,
      'category_stats': instance.categoryStats,
    };

_ProjectDto _$ProjectDtoFromJson(Map<String, dynamic> json) => _ProjectDto(
  id: (json['id'] as num).toInt(),
  slug: json['slug'] as String,
  title: json['title'] as String,
  subtitle: json['subtitle'] as String? ?? '',
  category: json['category'] as String? ?? '全栈架构',
  summary: json['summary'] as String,
  content: json['content'] as String? ?? '',
  coverUrl: json['cover_url'] as String?,
  techStack:
      (json['tech_stack'] as List<dynamic>?)
          ?.map((e) => e as String)
          .toList() ??
      const <String>[],
  repoUrl: json['repo_url'] as String?,
  demoUrl: json['demo_url'] as String?,
  highlight: json['highlight'] as bool? ?? false,
  displayOrder: (json['display_order'] as num?)?.toInt() ?? 0,
);

Map<String, dynamic> _$ProjectDtoToJson(_ProjectDto instance) =>
    <String, dynamic>{
      'id': instance.id,
      'slug': instance.slug,
      'title': instance.title,
      'subtitle': instance.subtitle,
      'category': instance.category,
      'summary': instance.summary,
      'content': instance.content,
      'cover_url': instance.coverUrl,
      'tech_stack': instance.techStack,
      'repo_url': instance.repoUrl,
      'demo_url': instance.demoUrl,
      'highlight': instance.highlight,
      'display_order': instance.displayOrder,
    };

_ResumeBundleDto _$ResumeBundleDtoFromJson(Map<String, dynamic> json) =>
    _ResumeBundleDto(
      profile: ProfileDto.fromJson(json['profile'] as Map<String, dynamic>),
      experiences:
          (json['experiences'] as List<dynamic>?)
              ?.map((e) => ExperienceDto.fromJson(e as Map<String, dynamic>))
              .toList() ??
          const <ExperienceDto>[],
      skills:
          (json['skills'] as List<dynamic>?)
              ?.map((e) => SkillDto.fromJson(e as Map<String, dynamic>))
              .toList() ??
          const <SkillDto>[],
      projects:
          (json['projects'] as List<dynamic>?)
              ?.map((e) => ProjectDto.fromJson(e as Map<String, dynamic>))
              .toList() ??
          const <ProjectDto>[],
    );

Map<String, dynamic> _$ResumeBundleDtoToJson(_ResumeBundleDto instance) =>
    <String, dynamic>{
      'profile': instance.profile,
      'experiences': instance.experiences,
      'skills': instance.skills,
      'projects': instance.projects,
    };

_VisitorMessageDto _$VisitorMessageDtoFromJson(Map<String, dynamic> json) =>
    _VisitorMessageDto(
      id: (json['id'] as num).toInt(),
      visitorName: json['visitor_name'] as String,
      company: json['company'] as String?,
      role: json['role'] as String?,
      contact: json['contact'] as String?,
      messageType: json['message_type'] as String? ?? 'GUESTBOOK',
      content: json['content'] as String,
      approved: json['approved'] as bool? ?? true,
      createdAt: json['created_at'] == null
          ? null
          : DateTime.parse(json['created_at'] as String),
    );

Map<String, dynamic> _$VisitorMessageDtoToJson(_VisitorMessageDto instance) =>
    <String, dynamic>{
      'id': instance.id,
      'visitor_name': instance.visitorName,
      'company': instance.company,
      'role': instance.role,
      'contact': instance.contact,
      'message_type': instance.messageType,
      'content': instance.content,
      'approved': instance.approved,
      'created_at': instance.createdAt?.toIso8601String(),
    };

_SubmitVisitorMessageRequest _$SubmitVisitorMessageRequestFromJson(
  Map<String, dynamic> json,
) => _SubmitVisitorMessageRequest(
  visitorName: json['visitor_name'] as String,
  company: json['company'] as String?,
  role: json['role'] as String?,
  contact: json['contact'] as String?,
  messageType: json['message_type'] as String? ?? 'INTERVIEW_INVITE',
  content: json['content'] as String,
);

Map<String, dynamic> _$SubmitVisitorMessageRequestToJson(
  _SubmitVisitorMessageRequest instance,
) => <String, dynamic>{
  'visitor_name': instance.visitorName,
  'company': instance.company,
  'role': instance.role,
  'contact': instance.contact,
  'message_type': instance.messageType,
  'content': instance.content,
};

_ProjectLikeStatsDto _$ProjectLikeStatsDtoFromJson(Map<String, dynamic> json) =>
    _ProjectLikeStatsDto(
      projectSlug: json['project_slug'] as String,
      likeCount: (json['like_count'] as num?)?.toInt() ?? 0,
      viewCount: (json['view_count'] as num?)?.toInt() ?? 0,
    );

Map<String, dynamic> _$ProjectLikeStatsDtoToJson(
  _ProjectLikeStatsDto instance,
) => <String, dynamic>{
  'project_slug': instance.projectSlug,
  'like_count': instance.likeCount,
  'view_count': instance.viewCount,
};

_TwinChatResponseDto _$TwinChatResponseDtoFromJson(Map<String, dynamic> json) =>
    _TwinChatResponseDto(
      answer: json['answer'] as String,
      toolsUsed:
          (json['tools_used'] as List<dynamic>?)
              ?.map((e) => e as String)
              .toList() ??
          const <String>[],
      degraded: json['degraded'] as bool? ?? false,
    );

Map<String, dynamic> _$TwinChatResponseDtoToJson(
  _TwinChatResponseDto instance,
) => <String, dynamic>{
  'answer': instance.answer,
  'tools_used': instance.toolsUsed,
  'degraded': instance.degraded,
};
