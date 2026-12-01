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

import '../features/resume/bloc/resume_bloc.dart' as _i1044;
import '../features/twin/bloc/twin_chat_bloc.dart' as _i527;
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
    final networkModule = _$NetworkModule();
    gh.factory<String>(
      () => networkModule.devResumeBaseUrl,
      instanceName: 'resumeBaseUrl',
      registerFor: {_dev},
    );
    gh.factory<String>(
      () => networkModule.devTwinBaseUrl,
      instanceName: 'twinBaseUrl',
      registerFor: {_dev},
    );
    gh.factory<String>(
      () => networkModule.devVisitorBaseUrl,
      instanceName: 'visitorBaseUrl',
      registerFor: {_dev},
    );
    gh.factory<String>(
      () => networkModule.prodResumeBaseUrl,
      instanceName: 'resumeBaseUrl',
      registerFor: {_prod},
    );
    gh.factory<String>(
      () => networkModule.prodVisitorBaseUrl,
      instanceName: 'visitorBaseUrl',
      registerFor: {_prod},
    );
    gh.factory<String>(
      () => networkModule.prodTwinBaseUrl,
      instanceName: 'twinBaseUrl',
      registerFor: {_prod},
    );
    gh.lazySingleton<_i385.FlspApiClient>(
      () => networkModule.apiClient(
        gh<String>(instanceName: 'resumeBaseUrl'),
        gh<String>(instanceName: 'visitorBaseUrl'),
        gh<String>(instanceName: 'twinBaseUrl'),
      ),
    );
    gh.factory<_i1044.ResumeBloc>(
      () => _i1044.ResumeBloc(gh<_i385.FlspApiClient>()),
    );
    gh.factory<_i527.TwinChatBloc>(
      () => _i527.TwinChatBloc(gh<_i385.FlspApiClient>()),
    );
    gh.factory<_i88.VisitorCubit>(
      () => _i88.VisitorCubit(gh<_i385.FlspApiClient>()),
    );
    return this;
  }
}

class _$NetworkModule extends _i464.NetworkModule {}
