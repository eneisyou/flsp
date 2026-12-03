// GENERATED CODE - DO NOT MODIFY BY HAND
// coverage:ignore-file
// ignore_for_file: type=lint, type=warning, deprecated_member_use, deprecated_member_use_from_same_package
// ignore_for_file: unused_element, deprecated_member_use, deprecated_member_use_from_same_package, use_function_type_syntax_for_parameters, unnecessary_const, avoid_init_to_null, invalid_override_different_default_values_named, prefer_expression_function_bodies, annotate_overrides, invalid_annotation_target, unnecessary_question_mark

part of 'visitor_bloc.dart';

// **************************************************************************
// FreezedGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// dart format off
T _$identity<T>(T value) => value;
/// @nodoc
mixin _$VisitorEvent {





@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorEvent);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'VisitorEvent()';
}


}

/// @nodoc
class $VisitorEventCopyWith<$Res>  {
$VisitorEventCopyWith(VisitorEvent _, $Res Function(VisitorEvent) __);
}


/// Adds pattern-matching-related methods to [VisitorEvent].
extension VisitorEventPatterns on VisitorEvent {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>({TResult Function( VisitorStarted value)?  started,TResult Function( VisitorMessageSubmitted value)?  messageSubmitted,TResult Function( VisitorProjectLiked value)?  projectLiked,TResult Function( VisitorFeedbackCleared value)?  feedbackCleared,required TResult orElse(),}){
final _that = this;
switch (_that) {
case VisitorStarted() when started != null:
return started(_that);case VisitorMessageSubmitted() when messageSubmitted != null:
return messageSubmitted(_that);case VisitorProjectLiked() when projectLiked != null:
return projectLiked(_that);case VisitorFeedbackCleared() when feedbackCleared != null:
return feedbackCleared(_that);case _:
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

@optionalTypeArgs TResult map<TResult extends Object?>({required TResult Function( VisitorStarted value)  started,required TResult Function( VisitorMessageSubmitted value)  messageSubmitted,required TResult Function( VisitorProjectLiked value)  projectLiked,required TResult Function( VisitorFeedbackCleared value)  feedbackCleared,}){
final _that = this;
switch (_that) {
case VisitorStarted():
return started(_that);case VisitorMessageSubmitted():
return messageSubmitted(_that);case VisitorProjectLiked():
return projectLiked(_that);case VisitorFeedbackCleared():
return feedbackCleared(_that);}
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>({TResult? Function( VisitorStarted value)?  started,TResult? Function( VisitorMessageSubmitted value)?  messageSubmitted,TResult? Function( VisitorProjectLiked value)?  projectLiked,TResult? Function( VisitorFeedbackCleared value)?  feedbackCleared,}){
final _that = this;
switch (_that) {
case VisitorStarted() when started != null:
return started(_that);case VisitorMessageSubmitted() when messageSubmitted != null:
return messageSubmitted(_that);case VisitorProjectLiked() when projectLiked != null:
return projectLiked(_that);case VisitorFeedbackCleared() when feedbackCleared != null:
return feedbackCleared(_that);case _:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>({TResult Function()?  started,TResult Function( SubmitVisitorMessageRequest request)?  messageSubmitted,TResult Function( String slug)?  projectLiked,TResult Function()?  feedbackCleared,required TResult orElse(),}) {final _that = this;
switch (_that) {
case VisitorStarted() when started != null:
return started();case VisitorMessageSubmitted() when messageSubmitted != null:
return messageSubmitted(_that.request);case VisitorProjectLiked() when projectLiked != null:
return projectLiked(_that.slug);case VisitorFeedbackCleared() when feedbackCleared != null:
return feedbackCleared();case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>({required TResult Function()  started,required TResult Function( SubmitVisitorMessageRequest request)  messageSubmitted,required TResult Function( String slug)  projectLiked,required TResult Function()  feedbackCleared,}) {final _that = this;
switch (_that) {
case VisitorStarted():
return started();case VisitorMessageSubmitted():
return messageSubmitted(_that.request);case VisitorProjectLiked():
return projectLiked(_that.slug);case VisitorFeedbackCleared():
return feedbackCleared();}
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>({TResult? Function()?  started,TResult? Function( SubmitVisitorMessageRequest request)?  messageSubmitted,TResult? Function( String slug)?  projectLiked,TResult? Function()?  feedbackCleared,}) {final _that = this;
switch (_that) {
case VisitorStarted() when started != null:
return started();case VisitorMessageSubmitted() when messageSubmitted != null:
return messageSubmitted(_that.request);case VisitorProjectLiked() when projectLiked != null:
return projectLiked(_that.slug);case VisitorFeedbackCleared() when feedbackCleared != null:
return feedbackCleared();case _:
  return null;

}
}

}

/// @nodoc


class VisitorStarted implements VisitorEvent {
  const VisitorStarted();
  






@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorStarted);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'VisitorEvent.started()';
}


}




/// @nodoc


class VisitorMessageSubmitted implements VisitorEvent {
  const VisitorMessageSubmitted(this.request);
  

 final  SubmitVisitorMessageRequest request;

/// Create a copy of VisitorEvent
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$VisitorMessageSubmittedCopyWith<VisitorMessageSubmitted> get copyWith => _$VisitorMessageSubmittedCopyWithImpl<VisitorMessageSubmitted>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorMessageSubmitted&&(identical(other.request, request) || other.request == request));
}


@override
int get hashCode {
    return Object.hash(runtimeType,request);
}

@override
String toString() {
    return 'VisitorEvent.messageSubmitted(request: $request)';
}


}

/// @nodoc
abstract mixin class $VisitorMessageSubmittedCopyWith<$Res> implements $VisitorEventCopyWith<$Res> {
  factory $VisitorMessageSubmittedCopyWith(VisitorMessageSubmitted value, $Res Function(VisitorMessageSubmitted) _then) = _$VisitorMessageSubmittedCopyWithImpl;
@useResult
$Res call({
 SubmitVisitorMessageRequest request
});


$SubmitVisitorMessageRequestCopyWith<$Res> get request;

}
/// @nodoc
class _$VisitorMessageSubmittedCopyWithImpl<$Res>
    implements $VisitorMessageSubmittedCopyWith<$Res> {
  _$VisitorMessageSubmittedCopyWithImpl(this._self, this._then);

  final VisitorMessageSubmitted _self;
  final $Res Function(VisitorMessageSubmitted) _then;

/// Create a copy of VisitorEvent
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') $Res call({Object? request = null,}) {
  return _then(VisitorMessageSubmitted(
null == request ? _self.request : request // ignore: cast_nullable_to_non_nullable
as SubmitVisitorMessageRequest,
  ));
}

/// Create a copy of VisitorEvent
/// with the given fields replaced by the non-null parameter values.
@override
@pragma('vm:prefer-inline')
$SubmitVisitorMessageRequestCopyWith<$Res> get request {
  
  return $SubmitVisitorMessageRequestCopyWith<$Res>(_self.request, (value) {
    return _then(_self.copyWith(request: value));
  });
}
}

/// @nodoc


class VisitorProjectLiked implements VisitorEvent {
  const VisitorProjectLiked(this.slug);
  

 final  String slug;

/// Create a copy of VisitorEvent
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$VisitorProjectLikedCopyWith<VisitorProjectLiked> get copyWith => _$VisitorProjectLikedCopyWithImpl<VisitorProjectLiked>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorProjectLiked&&(identical(other.slug, slug) || other.slug == slug));
}


@override
int get hashCode {
    return Object.hash(runtimeType,slug);
}

@override
String toString() {
    return 'VisitorEvent.projectLiked(slug: $slug)';
}


}

/// @nodoc
abstract mixin class $VisitorProjectLikedCopyWith<$Res> implements $VisitorEventCopyWith<$Res> {
  factory $VisitorProjectLikedCopyWith(VisitorProjectLiked value, $Res Function(VisitorProjectLiked) _then) = _$VisitorProjectLikedCopyWithImpl;
@useResult
$Res call({
 String slug
});




}
/// @nodoc
class _$VisitorProjectLikedCopyWithImpl<$Res>
    implements $VisitorProjectLikedCopyWith<$Res> {
  _$VisitorProjectLikedCopyWithImpl(this._self, this._then);

  final VisitorProjectLiked _self;
  final $Res Function(VisitorProjectLiked) _then;

/// Create a copy of VisitorEvent
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') $Res call({Object? slug = null,}) {
  return _then(VisitorProjectLiked(
null == slug ? _self.slug : slug // ignore: cast_nullable_to_non_nullable
as String,
  ));
}


}

/// @nodoc


class VisitorFeedbackCleared implements VisitorEvent {
  const VisitorFeedbackCleared();
  






@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorFeedbackCleared);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'VisitorEvent.feedbackCleared()';
}


}




/// @nodoc
mixin _$VisitorState {

 List<VisitorMessageDto> get messages; Map<String, ProjectLikeStatsDto> get projectStats; Set<String> get likedSlugs; bool get isLoading; bool get isSubmitting; String? get feedbackMessage; bool get usingDemoFallback;
/// Create a copy of VisitorState
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$VisitorStateCopyWith<VisitorState> get copyWith => _$VisitorStateCopyWithImpl<VisitorState>(this as VisitorState, _$identity);



@override
bool operator ==(Object other) {
  final _this = this as VisitorState;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorState&&const DeepCollectionEquality().equals(other.messages, _this.messages)&&const DeepCollectionEquality().equals(other.projectStats, _this.projectStats)&&const DeepCollectionEquality().equals(other.likedSlugs, _this.likedSlugs)&&(identical(other.isLoading, _this.isLoading) || other.isLoading == _this.isLoading)&&(identical(other.isSubmitting, _this.isSubmitting) || other.isSubmitting == _this.isSubmitting)&&(identical(other.feedbackMessage, _this.feedbackMessage) || other.feedbackMessage == _this.feedbackMessage)&&(identical(other.usingDemoFallback, _this.usingDemoFallback) || other.usingDemoFallback == _this.usingDemoFallback));
}


@override
int get hashCode {
  final _this = this as VisitorState;
  return Object.hash(runtimeType,const DeepCollectionEquality().hash(_this.messages),const DeepCollectionEquality().hash(_this.projectStats),const DeepCollectionEquality().hash(_this.likedSlugs),_this.isLoading,_this.isSubmitting,_this.feedbackMessage,_this.usingDemoFallback);
}

@override
String toString() {
  final _this = this as VisitorState;
  return 'VisitorState(messages: ${_this.messages}, projectStats: ${_this.projectStats}, likedSlugs: ${_this.likedSlugs}, isLoading: ${_this.isLoading}, isSubmitting: ${_this.isSubmitting}, feedbackMessage: ${_this.feedbackMessage}, usingDemoFallback: ${_this.usingDemoFallback})';
}


}

/// @nodoc
abstract mixin class $VisitorStateCopyWith<$Res>  {
  factory $VisitorStateCopyWith(VisitorState value, $Res Function(VisitorState) _then) = _$VisitorStateCopyWithImpl;
@useResult
$Res call({
 List<VisitorMessageDto> messages, Map<String, ProjectLikeStatsDto> projectStats, Set<String> likedSlugs, bool isLoading, bool isSubmitting, String? feedbackMessage, bool usingDemoFallback
});




}
/// @nodoc
class _$VisitorStateCopyWithImpl<$Res>
    implements $VisitorStateCopyWith<$Res> {
  _$VisitorStateCopyWithImpl(this._self, this._then);

  final VisitorState _self;
  final $Res Function(VisitorState) _then;

/// Create a copy of VisitorState
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? messages = null,Object? projectStats = null,Object? likedSlugs = null,Object? isLoading = null,Object? isSubmitting = null,Object? feedbackMessage = freezed,Object? usingDemoFallback = null,}) {
  return _then(VisitorState(
messages: null == messages ? _self.messages : messages // ignore: cast_nullable_to_non_nullable
as List<VisitorMessageDto>,projectStats: null == projectStats ? _self.projectStats : projectStats // ignore: cast_nullable_to_non_nullable
as Map<String, ProjectLikeStatsDto>,likedSlugs: null == likedSlugs ? _self.likedSlugs : likedSlugs // ignore: cast_nullable_to_non_nullable
as Set<String>,isLoading: null == isLoading ? _self.isLoading : isLoading // ignore: cast_nullable_to_non_nullable
as bool,isSubmitting: null == isSubmitting ? _self.isSubmitting : isSubmitting // ignore: cast_nullable_to_non_nullable
as bool,feedbackMessage: freezed == feedbackMessage ? _self.feedbackMessage : feedbackMessage // ignore: cast_nullable_to_non_nullable
as String?,usingDemoFallback: null == usingDemoFallback ? _self.usingDemoFallback : usingDemoFallback // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}

}


/// Adds pattern-matching-related methods to [VisitorState].
extension VisitorStatePatterns on VisitorState {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _VisitorState value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _VisitorState() when $default != null:
return $default(_that);case _:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _VisitorState value)  $default,){
final _that = this;
switch (_that) {
case _VisitorState():
return $default(_that);case _:
  throw StateError('Unexpected subclass');

}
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _VisitorState value)?  $default,){
final _that = this;
switch (_that) {
case _VisitorState() when $default != null:
return $default(_that);case _:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( List<VisitorMessageDto> messages,  Map<String, ProjectLikeStatsDto> projectStats,  Set<String> likedSlugs,  bool isLoading,  bool isSubmitting,  String? feedbackMessage,  bool usingDemoFallback)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _VisitorState() when $default != null:
return $default(_that.messages,_that.projectStats,_that.likedSlugs,_that.isLoading,_that.isSubmitting,_that.feedbackMessage,_that.usingDemoFallback);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( List<VisitorMessageDto> messages,  Map<String, ProjectLikeStatsDto> projectStats,  Set<String> likedSlugs,  bool isLoading,  bool isSubmitting,  String? feedbackMessage,  bool usingDemoFallback)  $default,) {final _that = this;
switch (_that) {
case _VisitorState():
return $default(_that.messages,_that.projectStats,_that.likedSlugs,_that.isLoading,_that.isSubmitting,_that.feedbackMessage,_that.usingDemoFallback);case _:
  throw StateError('Unexpected subclass');

}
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( List<VisitorMessageDto> messages,  Map<String, ProjectLikeStatsDto> projectStats,  Set<String> likedSlugs,  bool isLoading,  bool isSubmitting,  String? feedbackMessage,  bool usingDemoFallback)?  $default,) {final _that = this;
switch (_that) {
case _VisitorState() when $default != null:
return $default(_that.messages,_that.projectStats,_that.likedSlugs,_that.isLoading,_that.isSubmitting,_that.feedbackMessage,_that.usingDemoFallback);case _:
  return null;

}
}

}

/// @nodoc


class _VisitorState implements VisitorState {
  const _VisitorState({ List<VisitorMessageDto> messages = const <VisitorMessageDto>[],  Map<String, ProjectLikeStatsDto> projectStats = const <String, ProjectLikeStatsDto>{},  Set<String> likedSlugs = const <String>{}, this.isLoading = false, this.isSubmitting = false, this.feedbackMessage, this.usingDemoFallback = false}): _messages = messages,_projectStats = projectStats,_likedSlugs = likedSlugs;
  

 final  List<VisitorMessageDto> _messages;
@override@JsonKey() List<VisitorMessageDto> get messages {
  if (_messages is EqualUnmodifiableListView) return _messages;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_messages);
}

 final  Map<String, ProjectLikeStatsDto> _projectStats;
@override@JsonKey() Map<String, ProjectLikeStatsDto> get projectStats {
  if (_projectStats is EqualUnmodifiableMapView) return _projectStats;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableMapView(_projectStats);
}

 final  Set<String> _likedSlugs;
@override@JsonKey() Set<String> get likedSlugs {
  if (_likedSlugs is EqualUnmodifiableSetView) return _likedSlugs;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableSetView(_likedSlugs);
}

@override@JsonKey() final  bool isLoading;
@override@JsonKey() final  bool isSubmitting;
@override final  String? feedbackMessage;
@override@JsonKey() final  bool usingDemoFallback;

/// Create a copy of VisitorState
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$VisitorStateCopyWith<_VisitorState> get copyWith => __$VisitorStateCopyWithImpl<_VisitorState>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _VisitorState&&const DeepCollectionEquality().equals(other.messages, _messages)&&const DeepCollectionEquality().equals(other.projectStats, _projectStats)&&const DeepCollectionEquality().equals(other.likedSlugs, _likedSlugs)&&(identical(other.isLoading, isLoading) || other.isLoading == isLoading)&&(identical(other.isSubmitting, isSubmitting) || other.isSubmitting == isSubmitting)&&(identical(other.feedbackMessage, feedbackMessage) || other.feedbackMessage == feedbackMessage)&&(identical(other.usingDemoFallback, usingDemoFallback) || other.usingDemoFallback == usingDemoFallback));
}


@override
int get hashCode {
    return Object.hash(runtimeType,const DeepCollectionEquality().hash(_messages),const DeepCollectionEquality().hash(_projectStats),const DeepCollectionEquality().hash(_likedSlugs),isLoading,isSubmitting,feedbackMessage,usingDemoFallback);
}

@override
String toString() {
    return 'VisitorState(messages: $messages, projectStats: $projectStats, likedSlugs: $likedSlugs, isLoading: $isLoading, isSubmitting: $isSubmitting, feedbackMessage: $feedbackMessage, usingDemoFallback: $usingDemoFallback)';
}


}

/// @nodoc
abstract mixin class _$VisitorStateCopyWith<$Res> implements $VisitorStateCopyWith<$Res> {
  factory _$VisitorStateCopyWith(_VisitorState value, $Res Function(_VisitorState) _then) = __$VisitorStateCopyWithImpl;
@override @useResult
$Res call({
 List<VisitorMessageDto> messages, Map<String, ProjectLikeStatsDto> projectStats, Set<String> likedSlugs, bool isLoading, bool isSubmitting, String? feedbackMessage, bool usingDemoFallback
});




}
/// @nodoc
class __$VisitorStateCopyWithImpl<$Res>
    implements _$VisitorStateCopyWith<$Res> {
  __$VisitorStateCopyWithImpl(this._self, this._then);

  final _VisitorState _self;
  final $Res Function(_VisitorState) _then;

/// Create a copy of VisitorState
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? messages = null,Object? projectStats = null,Object? likedSlugs = null,Object? isLoading = null,Object? isSubmitting = null,Object? feedbackMessage = freezed,Object? usingDemoFallback = null,}) {
  return _then(_VisitorState(
messages: null == messages ? _self._messages : messages // ignore: cast_nullable_to_non_nullable
as List<VisitorMessageDto>,projectStats: null == projectStats ? _self._projectStats : projectStats // ignore: cast_nullable_to_non_nullable
as Map<String, ProjectLikeStatsDto>,likedSlugs: null == likedSlugs ? _self._likedSlugs : likedSlugs // ignore: cast_nullable_to_non_nullable
as Set<String>,isLoading: null == isLoading ? _self.isLoading : isLoading // ignore: cast_nullable_to_non_nullable
as bool,isSubmitting: null == isSubmitting ? _self.isSubmitting : isSubmitting // ignore: cast_nullable_to_non_nullable
as bool,feedbackMessage: freezed == feedbackMessage ? _self.feedbackMessage : feedbackMessage // ignore: cast_nullable_to_non_nullable
as String?,usingDemoFallback: null == usingDemoFallback ? _self.usingDemoFallback : usingDemoFallback // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}


}

// dart format on
