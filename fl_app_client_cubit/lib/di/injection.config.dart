// GENERATED CODE - DO NOT MODIFY BY HAND
// dart format width=80

// **************************************************************************
// InjectableConfigGenerator
// **************************************************************************

// ignore_for_file: type=lint
// coverage:ignore-file

// ignore_for_file: no_leading_underscores_for_library_prefixes

import 'package:da_pkg_common/da_pkg_common.dart' as _i385;
import 'package:get_it/get_it.dart' as _i174;
import 'package:injectable/injectable.dart' as _i526;

import '../domain/usecases/ask_digital_twin_use_case.dart' as _i1048;
import '../domain/usecases/filter_skills_by_category_use_case.dart' as _i961;
import '../domain/usecases/load_resume_overview_use_case.dart' as _i879;
import '../domain/usecases/submit_visitor_inquiry_use_case.dart' as _i940;
import '../domain/usecases/toggle_project_like_use_case.dart' as _i409;
import '../features/resume/cubit/resume_cubit.dart' as _i323;
import '../features/twin/cubit/twin_chat_cubit.dart' as _i743;
import '../features/visitor/cubit/visitor_cubit.dart' as _i88;
import 'injection.dart' as _i464;

const String _dev = 'dev';
const String _prod = 'prod';

extension GetItInjectableX on _i174.GetIt {
  // initializes the registration of main-scope dependencies inside of GetIt
  _i174.GetIt init({
    String? environment,
    _i526.EnvironmentFilter? environmentFilter,
  }) {
    final gh = _i526.GetItHelper(this, environment, environmentFilter);
    final dataDependencyModule = _$DataDependencyModule();
    gh.factory<_i961.FilterSkillsByCategoryUseCase>(
      () => const _i961.FilterSkillsByCategoryUseCase(),
    );
    gh.factory<String>(
      () => dataDependencyModule.devResumeBaseUrl,
      instanceName: 'resumeBaseUrl',
      registerFor: {_dev},
    );
    gh.factory<String>(
      () => dataDependencyModule.devTwinBaseUrl,
      instanceName: 'twinBaseUrl',
      registerFor: {_dev},
    );
    gh.factory<String>(
      () => dataDependencyModule.devVisitorBaseUrl,
      instanceName: 'visitorBaseUrl',
      registerFor: {_dev},
    );
    gh.factory<String>(
      () => dataDependencyModule.prodResumeBaseUrl,
      instanceName: 'resumeBaseUrl',
      registerFor: {_prod},
    );
    gh.factory<String>(
      () => dataDependencyModule.prodVisitorBaseUrl,
      instanceName: 'visitorBaseUrl',
      registerFor: {_prod},
    );
    gh.factory<String>(
      () => dataDependencyModule.prodTwinBaseUrl,
      instanceName: 'twinBaseUrl',
      registerFor: {_prod},
    );
    gh.lazySingleton<_i385.FlspApiClient>(
      () => dataDependencyModule.apiClient(
        gh<String>(instanceName: 'resumeBaseUrl'),
        gh<String>(instanceName: 'visitorBaseUrl'),
        gh<String>(instanceName: 'twinBaseUrl'),
      ),
    );
    gh.lazySingleton<_i385.ResumeRepository>(
      () => dataDependencyModule.resumeRepository(gh<_i385.FlspApiClient>()),
    );
    gh.lazySingleton<_i385.VisitorRepository>(
      () => dataDependencyModule.visitorRepository(gh<_i385.FlspApiClient>()),
    );
    gh.lazySingleton<_i385.TwinRepository>(
      () => dataDependencyModule.twinRepository(gh<_i385.FlspApiClient>()),
    );
    gh.factory<_i1048.AskDigitalTwinUseCase>(
      () => _i1048.AskDigitalTwinUseCase(gh<_i385.TwinRepository>()),
    );
    gh.factory<_i940.SubmitVisitorInquiryUseCase>(
      () => _i940.SubmitVisitorInquiryUseCase(gh<_i385.VisitorRepository>()),
    );
    gh.factory<_i409.ToggleProjectLikeUseCase>(
      () => _i409.ToggleProjectLikeUseCase(gh<_i385.VisitorRepository>()),
    );
    gh.factory<_i743.TwinChatCubit>(
      () => _i743.TwinChatCubit(gh<_i1048.AskDigitalTwinUseCase>()),
    );
    gh.factory<_i879.LoadResumeOverviewUseCase>(
      () => _i879.LoadResumeOverviewUseCase(gh<_i385.ResumeRepository>()),
    );
    gh.factory<_i88.VisitorCubit>(
      () => _i88.VisitorCubit(
        gh<_i385.VisitorRepository>(),
        gh<_i940.SubmitVisitorInquiryUseCase>(),
        gh<_i409.ToggleProjectLikeUseCase>(),
      ),
    );
    gh.factory<_i323.ResumeCubit>(
      () => _i323.ResumeCubit(
        gh<_i879.LoadResumeOverviewUseCase>(),
        gh<_i961.FilterSkillsByCategoryUseCase>(),
      ),
    );
    return this;
  }
}

class _$DataDependencyModule extends _i464.DataDependencyModule {}
