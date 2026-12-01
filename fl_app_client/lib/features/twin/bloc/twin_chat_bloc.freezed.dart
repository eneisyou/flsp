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
mixin _$TwinChatMessage {

 String get id; bool get isUser; String get text;/// 记录后端 Spring AI 2.0 触发的 `@Tool` 或 Resilience4j 降级工具名，渲染为科技青小徽标
 List<String> get toolsUsed; bool get degraded;
/// Create a copy of TwinChatMessage
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$TwinChatMessageCopyWith<TwinChatMessage> get copyWith => _$TwinChatMessageCopyWithImpl<TwinChatMessage>(this as TwinChatMessage, _$identity);



@override
bool operator ==(Object other) {
  final _this = this as TwinChatMessage;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatMessage&&(identical(other.id, _this.id) || other.id == _this.id)&&(identical(other.isUser, _this.isUser) || other.isUser == _this.isUser)&&(identical(other.text, _this.text) || other.text == _this.text)&&const DeepCollectionEquality().equals(other.toolsUsed, _this.toolsUsed)&&(identical(other.degraded, _this.degraded) || other.degraded == _this.degraded));
}


@override
int get hashCode {
  final _this = this as TwinChatMessage;
  return Object.hash(runtimeType,_this.id,_this.isUser,_this.text,const DeepCollectionEquality().hash(_this.toolsUsed),_this.degraded);
}

@override
String toString() {
  final _this = this as TwinChatMessage;
  return 'TwinChatMessage(id: ${_this.id}, isUser: ${_this.isUser}, text: ${_this.text}, toolsUsed: ${_this.toolsUsed}, degraded: ${_this.degraded})';
}


}

/// @nodoc
abstract mixin class $TwinChatMessageCopyWith<$Res>  {
  factory $TwinChatMessageCopyWith(TwinChatMessage value, $Res Function(TwinChatMessage) _then) = _$TwinChatMessageCopyWithImpl;
@useResult
$Res call({
 String id, bool isUser, String text, List<String> toolsUsed, bool degraded
});




}
/// @nodoc
class _$TwinChatMessageCopyWithImpl<$Res>
    implements $TwinChatMessageCopyWith<$Res> {
  _$TwinChatMessageCopyWithImpl(this._self, this._then);

  final TwinChatMessage _self;
  final $Res Function(TwinChatMessage) _then;

/// Create a copy of TwinChatMessage
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? id = null,Object? isUser = null,Object? text = null,Object? toolsUsed = null,Object? degraded = null,}) {
  return _then(TwinChatMessage(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as String,isUser: null == isUser ? _self.isUser : isUser // ignore: cast_nullable_to_non_nullable
as bool,text: null == text ? _self.text : text // ignore: cast_nullable_to_non_nullable
as String,toolsUsed: null == toolsUsed ? _self.toolsUsed : toolsUsed // ignore: cast_nullable_to_non_nullable
as List<String>,degraded: null == degraded ? _self.degraded : degraded // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}

}


/// Adds pattern-matching-related methods to [TwinChatMessage].
extension TwinChatMessagePatterns on TwinChatMessage {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _TwinChatMessage value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _TwinChatMessage() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _TwinChatMessage value)  $default,){
final _that = this;
switch (_that) {
case _TwinChatMessage():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _TwinChatMessage value)?  $default,){
final _that = this;
switch (_that) {
case _TwinChatMessage() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( String id,  bool isUser,  String text,  List<String> toolsUsed,  bool degraded)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _TwinChatMessage() when $default != null:
return $default(_that.id,_that.isUser,_that.text,_that.toolsUsed,_that.degraded);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( String id,  bool isUser,  String text,  List<String> toolsUsed,  bool degraded)  $default,) {final _that = this;
switch (_that) {
case _TwinChatMessage():
return $default(_that.id,_that.isUser,_that.text,_that.toolsUsed,_that.degraded);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( String id,  bool isUser,  String text,  List<String> toolsUsed,  bool degraded)?  $default,) {final _that = this;
switch (_that) {
case _TwinChatMessage() when $default != null:
return $default(_that.id,_that.isUser,_that.text,_that.toolsUsed,_that.degraded);case _:
  return null;

}
}

}

/// @nodoc


class _TwinChatMessage implements TwinChatMessage {
  const _TwinChatMessage({required this.id, required this.isUser, required this.text,  List<String> toolsUsed = const <String>[], this.degraded = false}): _toolsUsed = toolsUsed;
  

@override final  String id;
@override final  bool isUser;
@override final  String text;
/// 记录后端 Spring AI 2.0 触发的 `@Tool` 或 Resilience4j 降级工具名，渲染为科技青小徽标
 final  List<String> _toolsUsed;
/// 记录后端 Spring AI 2.0 触发的 `@Tool` 或 Resilience4j 降级工具名，渲染为科技青小徽标
@override@JsonKey() List<String> get toolsUsed {
  if (_toolsUsed is EqualUnmodifiableListView) return _toolsUsed;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_toolsUsed);
}

@override@JsonKey() final  bool degraded;

/// Create a copy of TwinChatMessage
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$TwinChatMessageCopyWith<_TwinChatMessage> get copyWith => __$TwinChatMessageCopyWithImpl<_TwinChatMessage>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _TwinChatMessage&&(identical(other.id, id) || other.id == id)&&(identical(other.isUser, isUser) || other.isUser == isUser)&&(identical(other.text, text) || other.text == text)&&const DeepCollectionEquality().equals(other.toolsUsed, _toolsUsed)&&(identical(other.degraded, degraded) || other.degraded == degraded));
}


@override
int get hashCode {
    return Object.hash(runtimeType,id,isUser,text,const DeepCollectionEquality().hash(_toolsUsed),degraded);
}

@override
String toString() {
    return 'TwinChatMessage(id: $id, isUser: $isUser, text: $text, toolsUsed: $toolsUsed, degraded: $degraded)';
}


}

/// @nodoc
abstract mixin class _$TwinChatMessageCopyWith<$Res> implements $TwinChatMessageCopyWith<$Res> {
  factory _$TwinChatMessageCopyWith(_TwinChatMessage value, $Res Function(_TwinChatMessage) _then) = __$TwinChatMessageCopyWithImpl;
@override @useResult
$Res call({
 String id, bool isUser, String text, List<String> toolsUsed, bool degraded
});




}
/// @nodoc
class __$TwinChatMessageCopyWithImpl<$Res>
    implements _$TwinChatMessageCopyWith<$Res> {
  __$TwinChatMessageCopyWithImpl(this._self, this._then);

  final _TwinChatMessage _self;
  final $Res Function(_TwinChatMessage) _then;

/// Create a copy of TwinChatMessage
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? id = null,Object? isUser = null,Object? text = null,Object? toolsUsed = null,Object? degraded = null,}) {
  return _then(_TwinChatMessage(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as String,isUser: null == isUser ? _self.isUser : isUser // ignore: cast_nullable_to_non_nullable
as bool,text: null == text ? _self.text : text // ignore: cast_nullable_to_non_nullable
as String,toolsUsed: null == toolsUsed ? _self._toolsUsed : toolsUsed // ignore: cast_nullable_to_non_nullable
as List<String>,degraded: null == degraded ? _self.degraded : degraded // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}


}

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

 List<TwinChatMessage> get messages; bool get isSpeaking; bool get usingDemoFallback;
/// Create a copy of TwinChatState
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$TwinChatStateCopyWith<TwinChatState> get copyWith => _$TwinChatStateCopyWithImpl<TwinChatState>(this as TwinChatState, _$identity);



@override
bool operator ==(Object other) {
  final _this = this as TwinChatState;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatState&&const DeepCollectionEquality().equals(other.messages, _this.messages)&&(identical(other.isSpeaking, _this.isSpeaking) || other.isSpeaking == _this.isSpeaking)&&(identical(other.usingDemoFallback, _this.usingDemoFallback) || other.usingDemoFallback == _this.usingDemoFallback));
}


@override
int get hashCode {
  final _this = this as TwinChatState;
  return Object.hash(runtimeType,const DeepCollectionEquality().hash(_this.messages),_this.isSpeaking,_this.usingDemoFallback);
}

@override
String toString() {
  final _this = this as TwinChatState;
  return 'TwinChatState(messages: ${_this.messages}, isSpeaking: ${_this.isSpeaking}, usingDemoFallback: ${_this.usingDemoFallback})';
}


}

/// @nodoc
abstract mixin class $TwinChatStateCopyWith<$Res>  {
  factory $TwinChatStateCopyWith(TwinChatState value, $Res Function(TwinChatState) _then) = _$TwinChatStateCopyWithImpl;
@useResult
$Res call({
 List<TwinChatMessage> messages, bool isSpeaking, bool usingDemoFallback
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
@pragma('vm:prefer-inline') @override $Res call({Object? messages = null,Object? isSpeaking = null,Object? usingDemoFallback = null,}) {
  return _then(TwinChatState(
messages: null == messages ? _self.messages : messages // ignore: cast_nullable_to_non_nullable
as List<TwinChatMessage>,isSpeaking: null == isSpeaking ? _self.isSpeaking : isSpeaking // ignore: cast_nullable_to_non_nullable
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( List<TwinChatMessage> messages,  bool isSpeaking,  bool usingDemoFallback)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _TwinChatState() when $default != null:
return $default(_that.messages,_that.isSpeaking,_that.usingDemoFallback);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( List<TwinChatMessage> messages,  bool isSpeaking,  bool usingDemoFallback)  $default,) {final _that = this;
switch (_that) {
case _TwinChatState():
return $default(_that.messages,_that.isSpeaking,_that.usingDemoFallback);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( List<TwinChatMessage> messages,  bool isSpeaking,  bool usingDemoFallback)?  $default,) {final _that = this;
switch (_that) {
case _TwinChatState() when $default != null:
return $default(_that.messages,_that.isSpeaking,_that.usingDemoFallback);case _:
  return null;

}
}

}

/// @nodoc


class _TwinChatState implements TwinChatState {
  const _TwinChatState({ List<TwinChatMessage> messages = const <TwinChatMessage>[], this.isSpeaking = false, this.usingDemoFallback = false}): _messages = messages;
  

 final  List<TwinChatMessage> _messages;
@override@JsonKey() List<TwinChatMessage> get messages {
  if (_messages is EqualUnmodifiableListView) return _messages;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_messages);
}

@override@JsonKey() final  bool isSpeaking;
@override@JsonKey() final  bool usingDemoFallback;

/// Create a copy of TwinChatState
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$TwinChatStateCopyWith<_TwinChatState> get copyWith => __$TwinChatStateCopyWithImpl<_TwinChatState>(this, _$identity);



@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _TwinChatState&&const DeepCollectionEquality().equals(other.messages, _messages)&&(identical(other.isSpeaking, isSpeaking) || other.isSpeaking == isSpeaking)&&(identical(other.usingDemoFallback, usingDemoFallback) || other.usingDemoFallback == usingDemoFallback));
}


@override
int get hashCode {
    return Object.hash(runtimeType,const DeepCollectionEquality().hash(_messages),isSpeaking,usingDemoFallback);
}

@override
String toString() {
    return 'TwinChatState(messages: $messages, isSpeaking: $isSpeaking, usingDemoFallback: $usingDemoFallback)';
}


}

/// @nodoc
abstract mixin class _$TwinChatStateCopyWith<$Res> implements $TwinChatStateCopyWith<$Res> {
  factory _$TwinChatStateCopyWith(_TwinChatState value, $Res Function(_TwinChatState) _then) = __$TwinChatStateCopyWithImpl;
@override @useResult
$Res call({
 List<TwinChatMessage> messages, bool isSpeaking, bool usingDemoFallback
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
@override @pragma('vm:prefer-inline') $Res call({Object? messages = null,Object? isSpeaking = null,Object? usingDemoFallback = null,}) {
  return _then(_TwinChatState(
messages: null == messages ? _self._messages : messages // ignore: cast_nullable_to_non_nullable
as List<TwinChatMessage>,isSpeaking: null == isSpeaking ? _self.isSpeaking : isSpeaking // ignore: cast_nullable_to_non_nullable
as bool,usingDemoFallback: null == usingDemoFallback ? _self.usingDemoFallback : usingDemoFallback // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}


}

// dart format on
