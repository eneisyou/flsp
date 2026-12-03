// GENERATED CODE - DO NOT MODIFY BY HAND
// coverage:ignore-file
// ignore_for_file: type=lint, type=warning, deprecated_member_use, deprecated_member_use_from_same_package
// ignore_for_file: unused_element, deprecated_member_use, deprecated_member_use_from_same_package, use_function_type_syntax_for_parameters, unnecessary_const, avoid_init_to_null, invalid_override_different_default_values_named, prefer_expression_function_bodies, annotate_overrides, invalid_annotation_target, unnecessary_question_mark

part of 'twin_chat_bloc.dart';

// **************************************************************************
// FreezedGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// dart format off
T _$identity<T>(T value) => value;
/// @nodoc
mixin _$TwinChatEvent {





@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatEvent);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'TwinChatEvent()';
}


}

/// @nodoc
class $TwinChatEventCopyWith<$Res>  {
$TwinChatEventCopyWith(TwinChatEvent _, $Res Function(TwinChatEvent) __);
}


/// Adds pattern-matching-related methods to [TwinChatEvent].
extension TwinChatEventPatterns on TwinChatEvent {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>({TResult Function( TwinChatQuestionAsked value)?  questionAsked,TResult Function( TwinChatConversationReset value)?  conversationReset,required TResult orElse(),}){
final _that = this;
switch (_that) {
case TwinChatQuestionAsked() when questionAsked != null:
return questionAsked(_that);case TwinChatConversationReset() when conversationReset != null:
return conversationReset(_that);case _:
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

@optionalTypeArgs TResult map<TResult extends Object?>({required TResult Function( TwinChatQuestionAsked value)  questionAsked,required TResult Function( TwinChatConversationReset value)  conversationReset,}){
final _that = this;
switch (_that) {
case TwinChatQuestionAsked():
return questionAsked(_that);case TwinChatConversationReset():
return conversationReset(_that);}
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>({TResult? Function( TwinChatQuestionAsked value)?  questionAsked,TResult? Function( TwinChatConversationReset value)?  conversationReset,}){
final _that = this;
switch (_that) {
case TwinChatQuestionAsked() when questionAsked != null:
return questionAsked(_that);case TwinChatConversationReset() when conversationReset != null:
return conversationReset(_that);case _:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>({TResult Function( String question)?  questionAsked,TResult Function()?  conversationReset,required TResult orElse(),}) {final _that = this;
switch (_that) {
case TwinChatQuestionAsked() when questionAsked != null:
return questionAsked(_that.question);case TwinChatConversationReset() when conversationReset != null:
return conversationReset();case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>({required TResult Function( String question)  questionAsked,required TResult Function()  conversationReset,}) {final _that = this;
switch (_that) {
case TwinChatQuestionAsked():
return questionAsked(_that.question);case TwinChatConversationReset():
return conversationReset();}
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>({TResult? Function( String question)?  questionAsked,TResult? Function()?  conversationReset,}) {final _that = this;
switch (_that) {
case TwinChatQuestionAsked() when questionAsked != null:
return questionAsked(_that.question);case TwinChatConversationReset() when conversationReset != null:
return conversationReset();case _:
  return null;

}
}

}

/// @nodoc


class TwinChatQuestionAsked implements TwinChatEvent {
  const TwinChatQuestionAsked(this.question);
  

 final  String question;

/// Create a copy of TwinChatEvent
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$TwinChatQuestionAskedCopyWith<TwinChatQuestionAsked> get copyWith => _$TwinChatQuestionAskedCopyWithImpl<TwinChatQuestionAsked>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatQuestionAsked&&(identical(other.question, question) || other.question == question));
}


@override
int get hashCode {
    return Object.hash(runtimeType,question);
}

@override
String toString() {
    return 'TwinChatEvent.questionAsked(question: $question)';
}


}

/// @nodoc
abstract mixin class $TwinChatQuestionAskedCopyWith<$Res> implements $TwinChatEventCopyWith<$Res> {
  factory $TwinChatQuestionAskedCopyWith(TwinChatQuestionAsked value, $Res Function(TwinChatQuestionAsked) _then) = _$TwinChatQuestionAskedCopyWithImpl;
@useResult
$Res call({
 String question
});




}
/// @nodoc
class _$TwinChatQuestionAskedCopyWithImpl<$Res>
    implements $TwinChatQuestionAskedCopyWith<$Res> {
  _$TwinChatQuestionAskedCopyWithImpl(this._self, this._then);

  final TwinChatQuestionAsked _self;
  final $Res Function(TwinChatQuestionAsked) _then;

/// Create a copy of TwinChatEvent
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') $Res call({Object? question = null,}) {
  return _then(TwinChatQuestionAsked(
null == question ? _self.question : question // ignore: cast_nullable_to_non_nullable
as String,
  ));
}


}

/// @nodoc


class TwinChatConversationReset implements TwinChatEvent {
  const TwinChatConversationReset();
  






@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatConversationReset);
}


@override
int get hashCode => runtimeType.hashCode;

@override
String toString() {
    return 'TwinChatEvent.conversationReset()';
}


}




/// @nodoc
mixin _$TwinChatState {

 List<TwinChatEntry> get messages; List<String> get suggestedQuestions; String? get sessionId; bool get isThinking; bool get usingDemoFallback;
/// Create a copy of TwinChatState
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$TwinChatStateCopyWith<TwinChatState> get copyWith => _$TwinChatStateCopyWithImpl<TwinChatState>(this as TwinChatState, _$identity);



@override
bool operator ==(Object other) {
  final _this = this as TwinChatState;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatState&&const DeepCollectionEquality().equals(other.messages, _this.messages)&&const DeepCollectionEquality().equals(other.suggestedQuestions, _this.suggestedQuestions)&&(identical(other.sessionId, _this.sessionId) || other.sessionId == _this.sessionId)&&(identical(other.isThinking, _this.isThinking) || other.isThinking == _this.isThinking)&&(identical(other.usingDemoFallback, _this.usingDemoFallback) || other.usingDemoFallback == _this.usingDemoFallback));
}


@override
int get hashCode {
  final _this = this as TwinChatState;
  return Object.hash(runtimeType,const DeepCollectionEquality().hash(_this.messages),const DeepCollectionEquality().hash(_this.suggestedQuestions),_this.sessionId,_this.isThinking,_this.usingDemoFallback);
}

@override
String toString() {
  final _this = this as TwinChatState;
  return 'TwinChatState(messages: ${_this.messages}, suggestedQuestions: ${_this.suggestedQuestions}, sessionId: ${_this.sessionId}, isThinking: ${_this.isThinking}, usingDemoFallback: ${_this.usingDemoFallback})';
}


}

/// @nodoc
abstract mixin class $TwinChatStateCopyWith<$Res>  {
  factory $TwinChatStateCopyWith(TwinChatState value, $Res Function(TwinChatState) _then) = _$TwinChatStateCopyWithImpl;
@useResult
$Res call({
 List<TwinChatEntry> messages, List<String> suggestedQuestions, String? sessionId, bool isThinking, bool usingDemoFallback
});




}
/// @nodoc
class _$TwinChatStateCopyWithImpl<$Res>
    implements $TwinChatStateCopyWith<$Res> {
  _$TwinChatStateCopyWithImpl(this._self, this._then);

  final TwinChatState _self;
  final $Res Function(TwinChatState) _then;

/// Create a copy of TwinChatState
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? messages = null,Object? suggestedQuestions = null,Object? sessionId = freezed,Object? isThinking = null,Object? usingDemoFallback = null,}) {
  return _then(TwinChatState(
messages: null == messages ? _self.messages : messages // ignore: cast_nullable_to_non_nullable
as List<TwinChatEntry>,suggestedQuestions: null == suggestedQuestions ? _self.suggestedQuestions : suggestedQuestions // ignore: cast_nullable_to_non_nullable
as List<String>,sessionId: freezed == sessionId ? _self.sessionId : sessionId // ignore: cast_nullable_to_non_nullable
as String?,isThinking: null == isThinking ? _self.isThinking : isThinking // ignore: cast_nullable_to_non_nullable
as bool,usingDemoFallback: null == usingDemoFallback ? _self.usingDemoFallback : usingDemoFallback // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}

}


/// Adds pattern-matching-related methods to [TwinChatState].
extension TwinChatStatePatterns on TwinChatState {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _TwinChatState value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _TwinChatState() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _TwinChatState value)  $default,){
final _that = this;
switch (_that) {
case _TwinChatState():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _TwinChatState value)?  $default,){
final _that = this;
switch (_that) {
case _TwinChatState() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( List<TwinChatEntry> messages,  List<String> suggestedQuestions,  String? sessionId,  bool isThinking,  bool usingDemoFallback)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _TwinChatState() when $default != null:
return $default(_that.messages,_that.suggestedQuestions,_that.sessionId,_that.isThinking,_that.usingDemoFallback);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( List<TwinChatEntry> messages,  List<String> suggestedQuestions,  String? sessionId,  bool isThinking,  bool usingDemoFallback)  $default,) {final _that = this;
switch (_that) {
case _TwinChatState():
return $default(_that.messages,_that.suggestedQuestions,_that.sessionId,_that.isThinking,_that.usingDemoFallback);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( List<TwinChatEntry> messages,  List<String> suggestedQuestions,  String? sessionId,  bool isThinking,  bool usingDemoFallback)?  $default,) {final _that = this;
switch (_that) {
case _TwinChatState() when $default != null:
return $default(_that.messages,_that.suggestedQuestions,_that.sessionId,_that.isThinking,_that.usingDemoFallback);case _:
  return null;

}
}

}

/// @nodoc


class _TwinChatState implements TwinChatState {
  const _TwinChatState({ List<TwinChatEntry> messages = const <TwinChatEntry>[],  List<String> suggestedQuestions = const <String>[], this.sessionId, this.isThinking = false, this.usingDemoFallback = false}): _messages = messages,_suggestedQuestions = suggestedQuestions;
  

 final  List<TwinChatEntry> _messages;
@override@JsonKey() List<TwinChatEntry> get messages {
  if (_messages is EqualUnmodifiableListView) return _messages;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_messages);
}

 final  List<String> _suggestedQuestions;
@override@JsonKey() List<String> get suggestedQuestions {
  if (_suggestedQuestions is EqualUnmodifiableListView) return _suggestedQuestions;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_suggestedQuestions);
}

@override final  String? sessionId;
@override@JsonKey() final  bool isThinking;
@override@JsonKey() final  bool usingDemoFallback;

/// Create a copy of TwinChatState
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$TwinChatStateCopyWith<_TwinChatState> get copyWith => __$TwinChatStateCopyWithImpl<_TwinChatState>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _TwinChatState&&const DeepCollectionEquality().equals(other.messages, _messages)&&const DeepCollectionEquality().equals(other.suggestedQuestions, _suggestedQuestions)&&(identical(other.sessionId, sessionId) || other.sessionId == sessionId)&&(identical(other.isThinking, isThinking) || other.isThinking == isThinking)&&(identical(other.usingDemoFallback, usingDemoFallback) || other.usingDemoFallback == usingDemoFallback));
}


@override
int get hashCode {
    return Object.hash(runtimeType,const DeepCollectionEquality().hash(_messages),const DeepCollectionEquality().hash(_suggestedQuestions),sessionId,isThinking,usingDemoFallback);
}

@override
String toString() {
    return 'TwinChatState(messages: $messages, suggestedQuestions: $suggestedQuestions, sessionId: $sessionId, isThinking: $isThinking, usingDemoFallback: $usingDemoFallback)';
}


}

/// @nodoc
abstract mixin class _$TwinChatStateCopyWith<$Res> implements $TwinChatStateCopyWith<$Res> {
  factory _$TwinChatStateCopyWith(_TwinChatState value, $Res Function(_TwinChatState) _then) = __$TwinChatStateCopyWithImpl;
@override @useResult
$Res call({
 List<TwinChatEntry> messages, List<String> suggestedQuestions, String? sessionId, bool isThinking, bool usingDemoFallback
});




}
/// @nodoc
class __$TwinChatStateCopyWithImpl<$Res>
    implements _$TwinChatStateCopyWith<$Res> {
  __$TwinChatStateCopyWithImpl(this._self, this._then);

  final _TwinChatState _self;
  final $Res Function(_TwinChatState) _then;

/// Create a copy of TwinChatState
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? messages = null,Object? suggestedQuestions = null,Object? sessionId = freezed,Object? isThinking = null,Object? usingDemoFallback = null,}) {
  return _then(_TwinChatState(
messages: null == messages ? _self._messages : messages // ignore: cast_nullable_to_non_nullable
as List<TwinChatEntry>,suggestedQuestions: null == suggestedQuestions ? _self._suggestedQuestions : suggestedQuestions // ignore: cast_nullable_to_non_nullable
as List<String>,sessionId: freezed == sessionId ? _self.sessionId : sessionId // ignore: cast_nullable_to_non_nullable
as String?,isThinking: null == isThinking ? _self.isThinking : isThinking // ignore: cast_nullable_to_non_nullable
as bool,usingDemoFallback: null == usingDemoFallback ? _self.usingDemoFallback : usingDemoFallback // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}


}

// dart format on
