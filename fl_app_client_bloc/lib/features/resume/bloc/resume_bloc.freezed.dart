// GENERATED CODE - DO NOT MODIFY BY HAND
// coverage:ignore-file
// ignore_for_file: type=lint, type=warning, deprecated_member_use, deprecated_member_use_from_same_package
// ignore_for_file: unused_element, deprecated_member_use, deprecated_member_use_from_same_package, use_function_type_syntax_for_parameters, unnecessary_const, avoid_init_to_null, invalid_override_different_default_values_named, prefer_expression_function_bodies, annotate_overrides, invalid_annotation_target, unnecessary_question_mark

part of 'resume_bloc.dart';

// **************************************************************************
// FreezedGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// dart format off
T _$identity<T>(T value) => value;
/// @nodoc
mixin _$ResumeEvent {





@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeEvent);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'ResumeEvent()';
}


}

/// @nodoc
class $ResumeEventCopyWith<$Res>  {
$ResumeEventCopyWith(ResumeEvent _, $Res Function(ResumeEvent) __);
}


/// Adds pattern-matching-related methods to [ResumeEvent].
extension ResumeEventPatterns on ResumeEvent {
/// A variant of `map` that fallback to returning `orElse`.
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case final Subclass value:
///     return ...;
///   case _:
///     return orElse();
/// }
/// ```

@optionalTypeArgs TResult maybeMap<TResult extends Object?>({TResult Function( ResumeStarted value)?  started,TResult Function( ResumeSkillFilterChanged value)?  skillFilterChanged,required TResult orElse(),}){
final _that = this;
switch (_that) {
case ResumeStarted() when started != null:
return started(_that);case ResumeSkillFilterChanged() when skillFilterChanged != null:
return skillFilterChanged(_that);case _:
  return orElse();

}
}
/// A `switch`-like method, using callbacks.
///
/// Callbacks receives the raw object, upcasted.
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case final Subclass value:
///     return ...;
///   case final Subclass2 value:
///     return ...;
/// }
/// ```

@optionalTypeArgs TResult map<TResult extends Object?>({required TResult Function( ResumeStarted value)  started,required TResult Function( ResumeSkillFilterChanged value)  skillFilterChanged,}){
final _that = this;
switch (_that) {
case ResumeStarted():
return started(_that);case ResumeSkillFilterChanged():
return skillFilterChanged(_that);}
}
/// A variant of `map` that fallback to returning `null`.
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case final Subclass value:
///     return ...;
///   case _:
///     return null;
/// }
/// ```

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>({TResult? Function( ResumeStarted value)?  started,TResult? Function( ResumeSkillFilterChanged value)?  skillFilterChanged,}){
final _that = this;
switch (_that) {
case ResumeStarted() when started != null:
return started(_that);case ResumeSkillFilterChanged() when skillFilterChanged != null:
return skillFilterChanged(_that);case _:
  return null;

}
}
/// A variant of `when` that fallback to an `orElse` callback.
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case Subclass(:final field):
///     return ...;
///   case _:
///     return orElse();
/// }
/// ```

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>({TResult Function()?  started,TResult Function( String? category)?  skillFilterChanged,required TResult orElse(),}) {final _that = this;
switch (_that) {
case ResumeStarted() when started != null:
return started();case ResumeSkillFilterChanged() when skillFilterChanged != null:
return skillFilterChanged(_that.category);case _:
  return orElse();

}
}
/// A `switch`-like method, using callbacks.
///
/// As opposed to `map`, this offers destructuring.
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case Subclass(:final field):
///     return ...;
///   case Subclass2(:final field2):
///     return ...;
/// }
/// ```

@optionalTypeArgs TResult when<TResult extends Object?>({required TResult Function()  started,required TResult Function( String? category)  skillFilterChanged,}) {final _that = this;
switch (_that) {
case ResumeStarted():
return started();case ResumeSkillFilterChanged():
return skillFilterChanged(_that.category);}
}
/// A variant of `when` that fallback to returning `null`
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case Subclass(:final field):
///     return ...;
///   case _:
///     return null;
/// }
/// ```

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>({TResult? Function()?  started,TResult? Function( String? category)?  skillFilterChanged,}) {final _that = this;
switch (_that) {
case ResumeStarted() when started != null:
return started();case ResumeSkillFilterChanged() when skillFilterChanged != null:
return skillFilterChanged(_that.category);case _:
  return null;

}
}

}

/// @nodoc


class ResumeStarted implements ResumeEvent {
  const ResumeStarted();
  






@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeStarted);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'ResumeEvent.started()';
}


}




/// @nodoc


class ResumeSkillFilterChanged implements ResumeEvent {
  const ResumeSkillFilterChanged(this.category);
  

 final  String? category;

/// Create a copy of ResumeEvent
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ResumeSkillFilterChangedCopyWith<ResumeSkillFilterChanged> get copyWith => _$ResumeSkillFilterChangedCopyWithImpl<ResumeSkillFilterChanged>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeSkillFilterChanged&&(identical(other.category, category) || other.category == category));
}


@override
int get hashCode {
    return Object.hash(runtimeType,category);
}

@override
String toString() {
    return 'ResumeEvent.skillFilterChanged(category: $category)';
}


}

/// @nodoc
abstract mixin class $ResumeSkillFilterChangedCopyWith<$Res> implements $ResumeEventCopyWith<$Res> {
  factory $ResumeSkillFilterChangedCopyWith(ResumeSkillFilterChanged value, $Res Function(ResumeSkillFilterChanged) _then) = _$ResumeSkillFilterChangedCopyWithImpl;
@useResult
$Res call({
 String? category
});




}
/// @nodoc
class _$ResumeSkillFilterChangedCopyWithImpl<$Res>
    implements $ResumeSkillFilterChangedCopyWith<$Res> {
  _$ResumeSkillFilterChangedCopyWithImpl(this._self, this._then);

  final ResumeSkillFilterChanged _self;
  final $Res Function(ResumeSkillFilterChanged) _then;

/// Create a copy of ResumeEvent
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') $Res call({Object? category = freezed,}) {
  return _then(ResumeSkillFilterChanged(
freezed == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String?,
  ));
}


}

/// @nodoc
mixin _$ResumeState {





@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeState);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'ResumeState()';
}


}

/// @nodoc
class $ResumeStateCopyWith<$Res>  {
$ResumeStateCopyWith(ResumeState _, $Res Function(ResumeState) __);
}


/// Adds pattern-matching-related methods to [ResumeState].
extension ResumeStatePatterns on ResumeState {
/// A variant of `map` that fallback to returning `orElse`.
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case final Subclass value:
///     return ...;
///   case _:
///     return orElse();
/// }
/// ```

@optionalTypeArgs TResult maybeMap<TResult extends Object?>({TResult Function( ResumeInitial value)?  initial,TResult Function( ResumeLoading value)?  loading,TResult Function( ResumeLoaded value)?  loaded,TResult Function( ResumeFailure value)?  failure,required TResult orElse(),}){
final _that = this;
switch (_that) {
case ResumeInitial() when initial != null:
return initial(_that);case ResumeLoading() when loading != null:
return loading(_that);case ResumeLoaded() when loaded != null:
return loaded(_that);case ResumeFailure() when failure != null:
return failure(_that);case _:
  return orElse();

}
}
/// A `switch`-like method, using callbacks.
///
/// Callbacks receives the raw object, upcasted.
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case final Subclass value:
///     return ...;
///   case final Subclass2 value:
///     return ...;
/// }
/// ```

@optionalTypeArgs TResult map<TResult extends Object?>({required TResult Function( ResumeInitial value)  initial,required TResult Function( ResumeLoading value)  loading,required TResult Function( ResumeLoaded value)  loaded,required TResult Function( ResumeFailure value)  failure,}){
final _that = this;
switch (_that) {
case ResumeInitial():
return initial(_that);case ResumeLoading():
return loading(_that);case ResumeLoaded():
return loaded(_that);case ResumeFailure():
return failure(_that);}
}
/// A variant of `map` that fallback to returning `null`.
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case final Subclass value:
///     return ...;
///   case _:
///     return null;
/// }
/// ```

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>({TResult? Function( ResumeInitial value)?  initial,TResult? Function( ResumeLoading value)?  loading,TResult? Function( ResumeLoaded value)?  loaded,TResult? Function( ResumeFailure value)?  failure,}){
final _that = this;
switch (_that) {
case ResumeInitial() when initial != null:
return initial(_that);case ResumeLoading() when loading != null:
return loading(_that);case ResumeLoaded() when loaded != null:
return loaded(_that);case ResumeFailure() when failure != null:
return failure(_that);case _:
  return null;

}
}
/// A variant of `when` that fallback to an `orElse` callback.
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case Subclass(:final field):
///     return ...;
///   case _:
///     return orElse();
/// }
/// ```

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>({TResult Function()?  initial,TResult Function()?  loading,TResult Function( ResumeBundleDto bundle,  ResumeAnalyticsDto analytics,  List<SkillDto> filteredSkills,  List<String> skillCategories,  String? selectedCategory,  bool usingDemoFallback,  String? notice)?  loaded,TResult Function( String message)?  failure,required TResult orElse(),}) {final _that = this;
switch (_that) {
case ResumeInitial() when initial != null:
return initial();case ResumeLoading() when loading != null:
return loading();case ResumeLoaded() when loaded != null:
return loaded(_that.bundle,_that.analytics,_that.filteredSkills,_that.skillCategories,_that.selectedCategory,_that.usingDemoFallback,_that.notice);case ResumeFailure() when failure != null:
return failure(_that.message);case _:
  return orElse();

}
}
/// A `switch`-like method, using callbacks.
///
/// As opposed to `map`, this offers destructuring.
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case Subclass(:final field):
///     return ...;
///   case Subclass2(:final field2):
///     return ...;
/// }
/// ```

@optionalTypeArgs TResult when<TResult extends Object?>({required TResult Function()  initial,required TResult Function()  loading,required TResult Function( ResumeBundleDto bundle,  ResumeAnalyticsDto analytics,  List<SkillDto> filteredSkills,  List<String> skillCategories,  String? selectedCategory,  bool usingDemoFallback,  String? notice)  loaded,required TResult Function( String message)  failure,}) {final _that = this;
switch (_that) {
case ResumeInitial():
return initial();case ResumeLoading():
return loading();case ResumeLoaded():
return loaded(_that.bundle,_that.analytics,_that.filteredSkills,_that.skillCategories,_that.selectedCategory,_that.usingDemoFallback,_that.notice);case ResumeFailure():
return failure(_that.message);}
}
/// A variant of `when` that fallback to returning `null`
///
/// It is equivalent to doing:
/// ```dart
/// switch (sealedClass) {
///   case Subclass(:final field):
///     return ...;
///   case _:
///     return null;
/// }
/// ```

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>({TResult? Function()?  initial,TResult? Function()?  loading,TResult? Function( ResumeBundleDto bundle,  ResumeAnalyticsDto analytics,  List<SkillDto> filteredSkills,  List<String> skillCategories,  String? selectedCategory,  bool usingDemoFallback,  String? notice)?  loaded,TResult? Function( String message)?  failure,}) {final _that = this;
switch (_that) {
case ResumeInitial() when initial != null:
return initial();case ResumeLoading() when loading != null:
return loading();case ResumeLoaded() when loaded != null:
return loaded(_that.bundle,_that.analytics,_that.filteredSkills,_that.skillCategories,_that.selectedCategory,_that.usingDemoFallback,_that.notice);case ResumeFailure() when failure != null:
return failure(_that.message);case _:
  return null;

}
}

}

/// @nodoc


class ResumeInitial implements ResumeState {
  const ResumeInitial();
  






@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeInitial);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'ResumeState.initial()';
}


}




/// @nodoc


class ResumeLoading implements ResumeState {
  const ResumeLoading();
  






@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeLoading);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'ResumeState.loading()';
}


}




/// @nodoc


class ResumeLoaded implements ResumeState {
  const ResumeLoaded({required this.bundle, required this.analytics,  List<SkillDto> filteredSkills = const <SkillDto>[],  List<String> skillCategories = const <String>['全部'], this.selectedCategory, this.usingDemoFallback = false, this.notice}): _filteredSkills = filteredSkills,_skillCategories = skillCategories;
  

 final  ResumeBundleDto bundle;
 final  ResumeAnalyticsDto analytics;
 final  List<SkillDto> _filteredSkills;
@JsonKey() List<SkillDto> get filteredSkills {
  if (_filteredSkills is EqualUnmodifiableListView) return _filteredSkills;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_filteredSkills);
}

 final  List<String> _skillCategories;
@JsonKey() List<String> get skillCategories {
  if (_skillCategories is EqualUnmodifiableListView) return _skillCategories;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_skillCategories);
}

 final  String? selectedCategory;
@JsonKey() final  bool usingDemoFallback;
 final  String? notice;

/// Create a copy of ResumeState
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ResumeLoadedCopyWith<ResumeLoaded> get copyWith => _$ResumeLoadedCopyWithImpl<ResumeLoaded>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeLoaded&&(identical(other.bundle, bundle) || other.bundle == bundle)&&(identical(other.analytics, analytics) || other.analytics == analytics)&&const DeepCollectionEquality().equals(other.filteredSkills, _filteredSkills)&&const DeepCollectionEquality().equals(other.skillCategories, _skillCategories)&&(identical(other.selectedCategory, selectedCategory) || other.selectedCategory == selectedCategory)&&(identical(other.usingDemoFallback, usingDemoFallback) || other.usingDemoFallback == usingDemoFallback)&&(identical(other.notice, notice) || other.notice == notice));
}


@override
int get hashCode {
    return Object.hash(runtimeType,bundle,analytics,const DeepCollectionEquality().hash(_filteredSkills),const DeepCollectionEquality().hash(_skillCategories),selectedCategory,usingDemoFallback,notice);
}

@override
String toString() {
    return 'ResumeState.loaded(bundle: $bundle, analytics: $analytics, filteredSkills: $filteredSkills, skillCategories: $skillCategories, selectedCategory: $selectedCategory, usingDemoFallback: $usingDemoFallback, notice: $notice)';
}


}

/// @nodoc
abstract mixin class $ResumeLoadedCopyWith<$Res> implements $ResumeStateCopyWith<$Res> {
  factory $ResumeLoadedCopyWith(ResumeLoaded value, $Res Function(ResumeLoaded) _then) = _$ResumeLoadedCopyWithImpl;
@useResult
$Res call({
 ResumeBundleDto bundle, ResumeAnalyticsDto analytics, List<SkillDto> filteredSkills, List<String> skillCategories, String? selectedCategory, bool usingDemoFallback, String? notice
});


$ResumeBundleDtoCopyWith<$Res> get bundle;$ResumeAnalyticsDtoCopyWith<$Res> get analytics;

}
/// @nodoc
class _$ResumeLoadedCopyWithImpl<$Res>
    implements $ResumeLoadedCopyWith<$Res> {
  _$ResumeLoadedCopyWithImpl(this._self, this._then);

  final ResumeLoaded _self;
  final $Res Function(ResumeLoaded) _then;

/// Create a copy of ResumeState
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') $Res call({Object? bundle = null,Object? analytics = null,Object? filteredSkills = null,Object? skillCategories = null,Object? selectedCategory = freezed,Object? usingDemoFallback = null,Object? notice = freezed,}) {
  return _then(ResumeLoaded(
bundle: null == bundle ? _self.bundle : bundle // ignore: cast_nullable_to_non_nullable
as ResumeBundleDto,analytics: null == analytics ? _self.analytics : analytics // ignore: cast_nullable_to_non_nullable
as ResumeAnalyticsDto,filteredSkills: null == filteredSkills ? _self._filteredSkills : filteredSkills // ignore: cast_nullable_to_non_nullable
as List<SkillDto>,skillCategories: null == skillCategories ? _self._skillCategories : skillCategories // ignore: cast_nullable_to_non_nullable
as List<String>,selectedCategory: freezed == selectedCategory ? _self.selectedCategory : selectedCategory // ignore: cast_nullable_to_non_nullable
as String?,usingDemoFallback: null == usingDemoFallback ? _self.usingDemoFallback : usingDemoFallback // ignore: cast_nullable_to_non_nullable
as bool,notice: freezed == notice ? _self.notice : notice // ignore: cast_nullable_to_non_nullable
as String?,
  ));
}

/// Create a copy of ResumeState
/// with the given fields replaced by the non-null parameter values.
@override
@pragma('vm:prefer-inline')
$ResumeBundleDtoCopyWith<$Res> get bundle {
  
  return $ResumeBundleDtoCopyWith<$Res>(_self.bundle, (value) {
    return _then(_self.copyWith(bundle: value));
  });
}/// Create a copy of ResumeState
/// with the given fields replaced by the non-null parameter values.
@override
@pragma('vm:prefer-inline')
$ResumeAnalyticsDtoCopyWith<$Res> get analytics {
  
  return $ResumeAnalyticsDtoCopyWith<$Res>(_self.analytics, (value) {
    return _then(_self.copyWith(analytics: value));
  });
}
}

/// @nodoc


class ResumeFailure implements ResumeState {
  const ResumeFailure(this.message);
  

 final  String message;

/// Create a copy of ResumeState
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ResumeFailureCopyWith<ResumeFailure> get copyWith => _$ResumeFailureCopyWithImpl<ResumeFailure>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeFailure&&(identical(other.message, message) || other.message == message));
}


@override
int get hashCode {
    return Object.hash(runtimeType,message);
}

@override
String toString() {
    return 'ResumeState.failure(message: $message)';
}


}

/// @nodoc
abstract mixin class $ResumeFailureCopyWith<$Res> implements $ResumeStateCopyWith<$Res> {
  factory $ResumeFailureCopyWith(ResumeFailure value, $Res Function(ResumeFailure) _then) = _$ResumeFailureCopyWithImpl;
@useResult
$Res call({
 String message
});




}
/// @nodoc
class _$ResumeFailureCopyWithImpl<$Res>
    implements $ResumeFailureCopyWith<$Res> {
  _$ResumeFailureCopyWithImpl(this._self, this._then);

  final ResumeFailure _self;
  final $Res Function(ResumeFailure) _then;

/// Create a copy of ResumeState
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') $Res call({Object? message = null,}) {
  return _then(ResumeFailure(
null == message ? _self.message : message // ignore: cast_nullable_to_non_nullable
as String,
  ));
}


}

// dart format on
