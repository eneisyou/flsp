// GENERATED CODE - DO NOT MODIFY BY HAND
// coverage:ignore-file
// ignore_for_file: type=lint, type=warning, deprecated_member_use, deprecated_member_use_from_same_package
// ignore_for_file: unused_element, deprecated_member_use, deprecated_member_use_from_same_package, use_function_type_syntax_for_parameters, unnecessary_const, avoid_init_to_null, invalid_override_different_default_values_named, prefer_expression_function_bodies, annotate_overrides, invalid_annotation_target, unnecessary_question_mark

part of 'resume_models.dart';

// **************************************************************************
// FreezedGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// dart format off
T _$identity<T>(T value) => value;

/// @nodoc
mixin _$ProfileDto {

 int get id;@JsonKey(name: 'full_name') String get fullName; String get headline; String get bio; String get location; String get email;@JsonKey(name: 'github_url') String? get githubUrl;@JsonKey(name: 'avatar_model_url') String? get avatarModelUrl;@JsonKey(name: 'open_to_work') bool get openToWork;
/// Create a copy of ProfileDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ProfileDtoCopyWith<ProfileDto> get copyWith => _$ProfileDtoCopyWithImpl<ProfileDto>(this as ProfileDto, _$identity);

  /// Serializes this ProfileDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as ProfileDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is ProfileDto&&(identical(other.id, _this.id) || other.id == _this.id)&&(identical(other.fullName, _this.fullName) || other.fullName == _this.fullName)&&(identical(other.headline, _this.headline) || other.headline == _this.headline)&&(identical(other.bio, _this.bio) || other.bio == _this.bio)&&(identical(other.location, _this.location) || other.location == _this.location)&&(identical(other.email, _this.email) || other.email == _this.email)&&(identical(other.githubUrl, _this.githubUrl) || other.githubUrl == _this.githubUrl)&&(identical(other.avatarModelUrl, _this.avatarModelUrl) || other.avatarModelUrl == _this.avatarModelUrl)&&(identical(other.openToWork, _this.openToWork) || other.openToWork == _this.openToWork));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as ProfileDto;
  return Object.hash(runtimeType,_this.id,_this.fullName,_this.headline,_this.bio,_this.location,_this.email,_this.githubUrl,_this.avatarModelUrl,_this.openToWork);
}

@override
String toString() {
  final _this = this as ProfileDto;
  return 'ProfileDto(id: ${_this.id}, fullName: ${_this.fullName}, headline: ${_this.headline}, bio: ${_this.bio}, location: ${_this.location}, email: ${_this.email}, githubUrl: ${_this.githubUrl}, avatarModelUrl: ${_this.avatarModelUrl}, openToWork: ${_this.openToWork})';
}


}

/// @nodoc
abstract mixin class $ProfileDtoCopyWith<$Res>  {
  factory $ProfileDtoCopyWith(ProfileDto value, $Res Function(ProfileDto) _then) = _$ProfileDtoCopyWithImpl;
@useResult
$Res call({
 int id,@JsonKey(name: 'full_name') String fullName, String headline, String bio, String location, String email,@JsonKey(name: 'github_url') String? githubUrl,@JsonKey(name: 'avatar_model_url') String? avatarModelUrl,@JsonKey(name: 'open_to_work') bool openToWork
});




}
/// @nodoc
class _$ProfileDtoCopyWithImpl<$Res>
    implements $ProfileDtoCopyWith<$Res> {
  _$ProfileDtoCopyWithImpl(this._self, this._then);

  final ProfileDto _self;
  final $Res Function(ProfileDto) _then;

/// Create a copy of ProfileDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? id = null,Object? fullName = null,Object? headline = null,Object? bio = null,Object? location = null,Object? email = null,Object? githubUrl = freezed,Object? avatarModelUrl = freezed,Object? openToWork = null,}) {
  return _then(ProfileDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,fullName: null == fullName ? _self.fullName : fullName // ignore: cast_nullable_to_non_nullable
as String,headline: null == headline ? _self.headline : headline // ignore: cast_nullable_to_non_nullable
as String,bio: null == bio ? _self.bio : bio // ignore: cast_nullable_to_non_nullable
as String,location: null == location ? _self.location : location // ignore: cast_nullable_to_non_nullable
as String,email: null == email ? _self.email : email // ignore: cast_nullable_to_non_nullable
as String,githubUrl: freezed == githubUrl ? _self.githubUrl : githubUrl // ignore: cast_nullable_to_non_nullable
as String?,avatarModelUrl: freezed == avatarModelUrl ? _self.avatarModelUrl : avatarModelUrl // ignore: cast_nullable_to_non_nullable
as String?,openToWork: null == openToWork ? _self.openToWork : openToWork // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}

}


/// Adds pattern-matching-related methods to [ProfileDto].
extension ProfileDtoPatterns on ProfileDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _ProfileDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _ProfileDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _ProfileDto value)  $default,){
final _that = this;
switch (_that) {
case _ProfileDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _ProfileDto value)?  $default,){
final _that = this;
switch (_that) {
case _ProfileDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( int id, @JsonKey(name: 'full_name')  String fullName,  String headline,  String bio,  String location,  String email, @JsonKey(name: 'github_url')  String? githubUrl, @JsonKey(name: 'avatar_model_url')  String? avatarModelUrl, @JsonKey(name: 'open_to_work')  bool openToWork)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _ProfileDto() when $default != null:
return $default(_that.id,_that.fullName,_that.headline,_that.bio,_that.location,_that.email,_that.githubUrl,_that.avatarModelUrl,_that.openToWork);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( int id, @JsonKey(name: 'full_name')  String fullName,  String headline,  String bio,  String location,  String email, @JsonKey(name: 'github_url')  String? githubUrl, @JsonKey(name: 'avatar_model_url')  String? avatarModelUrl, @JsonKey(name: 'open_to_work')  bool openToWork)  $default,) {final _that = this;
switch (_that) {
case _ProfileDto():
return $default(_that.id,_that.fullName,_that.headline,_that.bio,_that.location,_that.email,_that.githubUrl,_that.avatarModelUrl,_that.openToWork);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( int id, @JsonKey(name: 'full_name')  String fullName,  String headline,  String bio,  String location,  String email, @JsonKey(name: 'github_url')  String? githubUrl, @JsonKey(name: 'avatar_model_url')  String? avatarModelUrl, @JsonKey(name: 'open_to_work')  bool openToWork)?  $default,) {final _that = this;
switch (_that) {
case _ProfileDto() when $default != null:
return $default(_that.id,_that.fullName,_that.headline,_that.bio,_that.location,_that.email,_that.githubUrl,_that.avatarModelUrl,_that.openToWork);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _ProfileDto implements ProfileDto {
  const _ProfileDto({required this.id, @JsonKey(name: 'full_name') required this.fullName, required this.headline, this.bio = '', this.location = '', this.email = '', @JsonKey(name: 'github_url') this.githubUrl, @JsonKey(name: 'avatar_model_url') this.avatarModelUrl, @JsonKey(name: 'open_to_work') this.openToWork = true});
  factory _ProfileDto.fromJson(Map<String, dynamic> json) => _$ProfileDtoFromJson(json);

@override final  int id;
@override@JsonKey(name: 'full_name') final  String fullName;
@override final  String headline;
@override@JsonKey() final  String bio;
@override@JsonKey() final  String location;
@override@JsonKey() final  String email;
@override@JsonKey(name: 'github_url') final  String? githubUrl;
@override@JsonKey(name: 'avatar_model_url') final  String? avatarModelUrl;
@override@JsonKey(name: 'open_to_work') final  bool openToWork;

/// Create a copy of ProfileDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$ProfileDtoCopyWith<_ProfileDto> get copyWith => __$ProfileDtoCopyWithImpl<_ProfileDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$ProfileDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _ProfileDto&&(identical(other.id, id) || other.id == id)&&(identical(other.fullName, fullName) || other.fullName == fullName)&&(identical(other.headline, headline) || other.headline == headline)&&(identical(other.bio, bio) || other.bio == bio)&&(identical(other.location, location) || other.location == location)&&(identical(other.email, email) || other.email == email)&&(identical(other.githubUrl, githubUrl) || other.githubUrl == githubUrl)&&(identical(other.avatarModelUrl, avatarModelUrl) || other.avatarModelUrl == avatarModelUrl)&&(identical(other.openToWork, openToWork) || other.openToWork == openToWork));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,id,fullName,headline,bio,location,email,githubUrl,avatarModelUrl,openToWork);
}

@override
String toString() {
    return 'ProfileDto(id: $id, fullName: $fullName, headline: $headline, bio: $bio, location: $location, email: $email, githubUrl: $githubUrl, avatarModelUrl: $avatarModelUrl, openToWork: $openToWork)';
}


}

/// @nodoc
abstract mixin class _$ProfileDtoCopyWith<$Res> implements $ProfileDtoCopyWith<$Res> {
  factory _$ProfileDtoCopyWith(_ProfileDto value, $Res Function(_ProfileDto) _then) = __$ProfileDtoCopyWithImpl;
@override @useResult
$Res call({
 int id,@JsonKey(name: 'full_name') String fullName, String headline, String bio, String location, String email,@JsonKey(name: 'github_url') String? githubUrl,@JsonKey(name: 'avatar_model_url') String? avatarModelUrl,@JsonKey(name: 'open_to_work') bool openToWork
});




}
/// @nodoc
class __$ProfileDtoCopyWithImpl<$Res>
    implements _$ProfileDtoCopyWith<$Res> {
  __$ProfileDtoCopyWithImpl(this._self, this._then);

  final _ProfileDto _self;
  final $Res Function(_ProfileDto) _then;

/// Create a copy of ProfileDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? id = null,Object? fullName = null,Object? headline = null,Object? bio = null,Object? location = null,Object? email = null,Object? githubUrl = freezed,Object? avatarModelUrl = freezed,Object? openToWork = null,}) {
  return _then(_ProfileDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,fullName: null == fullName ? _self.fullName : fullName // ignore: cast_nullable_to_non_nullable
as String,headline: null == headline ? _self.headline : headline // ignore: cast_nullable_to_non_nullable
as String,bio: null == bio ? _self.bio : bio // ignore: cast_nullable_to_non_nullable
as String,location: null == location ? _self.location : location // ignore: cast_nullable_to_non_nullable
as String,email: null == email ? _self.email : email // ignore: cast_nullable_to_non_nullable
as String,githubUrl: freezed == githubUrl ? _self.githubUrl : githubUrl // ignore: cast_nullable_to_non_nullable
as String?,avatarModelUrl: freezed == avatarModelUrl ? _self.avatarModelUrl : avatarModelUrl // ignore: cast_nullable_to_non_nullable
as String?,openToWork: null == openToWork ? _self.openToWork : openToWork // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}


}


/// @nodoc
mixin _$ExperienceDto {

 int get id; String get period; String get organization; String get role; String get icon; List<String> get highlights;@JsonKey(name: 'camera_preset') String get cameraPreset;@JsonKey(name: 'display_order') int get displayOrder;
/// Create a copy of ExperienceDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ExperienceDtoCopyWith<ExperienceDto> get copyWith => _$ExperienceDtoCopyWithImpl<ExperienceDto>(this as ExperienceDto, _$identity);

  /// Serializes this ExperienceDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as ExperienceDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is ExperienceDto&&(identical(other.id, _this.id) || other.id == _this.id)&&(identical(other.period, _this.period) || other.period == _this.period)&&(identical(other.organization, _this.organization) || other.organization == _this.organization)&&(identical(other.role, _this.role) || other.role == _this.role)&&(identical(other.icon, _this.icon) || other.icon == _this.icon)&&const DeepCollectionEquality().equals(other.highlights, _this.highlights)&&(identical(other.cameraPreset, _this.cameraPreset) || other.cameraPreset == _this.cameraPreset)&&(identical(other.displayOrder, _this.displayOrder) || other.displayOrder == _this.displayOrder));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as ExperienceDto;
  return Object.hash(runtimeType,_this.id,_this.period,_this.organization,_this.role,_this.icon,const DeepCollectionEquality().hash(_this.highlights),_this.cameraPreset,_this.displayOrder);
}

@override
String toString() {
  final _this = this as ExperienceDto;
  return 'ExperienceDto(id: ${_this.id}, period: ${_this.period}, organization: ${_this.organization}, role: ${_this.role}, icon: ${_this.icon}, highlights: ${_this.highlights}, cameraPreset: ${_this.cameraPreset}, displayOrder: ${_this.displayOrder})';
}


}

/// @nodoc
abstract mixin class $ExperienceDtoCopyWith<$Res>  {
  factory $ExperienceDtoCopyWith(ExperienceDto value, $Res Function(ExperienceDto) _then) = _$ExperienceDtoCopyWithImpl;
@useResult
$Res call({
 int id, String period, String organization, String role, String icon, List<String> highlights,@JsonKey(name: 'camera_preset') String cameraPreset,@JsonKey(name: 'display_order') int displayOrder
});




}
/// @nodoc
class _$ExperienceDtoCopyWithImpl<$Res>
    implements $ExperienceDtoCopyWith<$Res> {
  _$ExperienceDtoCopyWithImpl(this._self, this._then);

  final ExperienceDto _self;
  final $Res Function(ExperienceDto) _then;

/// Create a copy of ExperienceDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? id = null,Object? period = null,Object? organization = null,Object? role = null,Object? icon = null,Object? highlights = null,Object? cameraPreset = null,Object? displayOrder = null,}) {
  return _then(ExperienceDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,period: null == period ? _self.period : period // ignore: cast_nullable_to_non_nullable
as String,organization: null == organization ? _self.organization : organization // ignore: cast_nullable_to_non_nullable
as String,role: null == role ? _self.role : role // ignore: cast_nullable_to_non_nullable
as String,icon: null == icon ? _self.icon : icon // ignore: cast_nullable_to_non_nullable
as String,highlights: null == highlights ? _self.highlights : highlights // ignore: cast_nullable_to_non_nullable
as List<String>,cameraPreset: null == cameraPreset ? _self.cameraPreset : cameraPreset // ignore: cast_nullable_to_non_nullable
as String,displayOrder: null == displayOrder ? _self.displayOrder : displayOrder // ignore: cast_nullable_to_non_nullable
as int,
  ));
}

}


/// Adds pattern-matching-related methods to [ExperienceDto].
extension ExperienceDtoPatterns on ExperienceDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _ExperienceDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _ExperienceDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _ExperienceDto value)  $default,){
final _that = this;
switch (_that) {
case _ExperienceDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _ExperienceDto value)?  $default,){
final _that = this;
switch (_that) {
case _ExperienceDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( int id,  String period,  String organization,  String role,  String icon,  List<String> highlights, @JsonKey(name: 'camera_preset')  String cameraPreset, @JsonKey(name: 'display_order')  int displayOrder)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _ExperienceDto() when $default != null:
return $default(_that.id,_that.period,_that.organization,_that.role,_that.icon,_that.highlights,_that.cameraPreset,_that.displayOrder);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( int id,  String period,  String organization,  String role,  String icon,  List<String> highlights, @JsonKey(name: 'camera_preset')  String cameraPreset, @JsonKey(name: 'display_order')  int displayOrder)  $default,) {final _that = this;
switch (_that) {
case _ExperienceDto():
return $default(_that.id,_that.period,_that.organization,_that.role,_that.icon,_that.highlights,_that.cameraPreset,_that.displayOrder);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( int id,  String period,  String organization,  String role,  String icon,  List<String> highlights, @JsonKey(name: 'camera_preset')  String cameraPreset, @JsonKey(name: 'display_order')  int displayOrder)?  $default,) {final _that = this;
switch (_that) {
case _ExperienceDto() when $default != null:
return $default(_that.id,_that.period,_that.organization,_that.role,_that.icon,_that.highlights,_that.cameraPreset,_that.displayOrder);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _ExperienceDto implements ExperienceDto {
  const _ExperienceDto({required this.id, required this.period, required this.organization, required this.role, this.icon = 'work',  List<String> highlights = const <String>[], @JsonKey(name: 'camera_preset') this.cameraPreset = 'closeup_left', @JsonKey(name: 'display_order') this.displayOrder = 0}): _highlights = highlights;
  factory _ExperienceDto.fromJson(Map<String, dynamic> json) => _$ExperienceDtoFromJson(json);

@override final  int id;
@override final  String period;
@override final  String organization;
@override final  String role;
@override@JsonKey() final  String icon;
 final  List<String> _highlights;
@override@JsonKey() List<String> get highlights {
  if (_highlights is EqualUnmodifiableListView) return _highlights;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_highlights);
}

@override@JsonKey(name: 'camera_preset') final  String cameraPreset;
@override@JsonKey(name: 'display_order') final  int displayOrder;

/// Create a copy of ExperienceDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$ExperienceDtoCopyWith<_ExperienceDto> get copyWith => __$ExperienceDtoCopyWithImpl<_ExperienceDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$ExperienceDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _ExperienceDto&&(identical(other.id, id) || other.id == id)&&(identical(other.period, period) || other.period == period)&&(identical(other.organization, organization) || other.organization == organization)&&(identical(other.role, role) || other.role == role)&&(identical(other.icon, icon) || other.icon == icon)&&const DeepCollectionEquality().equals(other.highlights, _highlights)&&(identical(other.cameraPreset, cameraPreset) || other.cameraPreset == cameraPreset)&&(identical(other.displayOrder, displayOrder) || other.displayOrder == displayOrder));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,id,period,organization,role,icon,const DeepCollectionEquality().hash(_highlights),cameraPreset,displayOrder);
}

@override
String toString() {
    return 'ExperienceDto(id: $id, period: $period, organization: $organization, role: $role, icon: $icon, highlights: $highlights, cameraPreset: $cameraPreset, displayOrder: $displayOrder)';
}


}

/// @nodoc
abstract mixin class _$ExperienceDtoCopyWith<$Res> implements $ExperienceDtoCopyWith<$Res> {
  factory _$ExperienceDtoCopyWith(_ExperienceDto value, $Res Function(_ExperienceDto) _then) = __$ExperienceDtoCopyWithImpl;
@override @useResult
$Res call({
 int id, String period, String organization, String role, String icon, List<String> highlights,@JsonKey(name: 'camera_preset') String cameraPreset,@JsonKey(name: 'display_order') int displayOrder
});




}
/// @nodoc
class __$ExperienceDtoCopyWithImpl<$Res>
    implements _$ExperienceDtoCopyWith<$Res> {
  __$ExperienceDtoCopyWithImpl(this._self, this._then);

  final _ExperienceDto _self;
  final $Res Function(_ExperienceDto) _then;

/// Create a copy of ExperienceDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? id = null,Object? period = null,Object? organization = null,Object? role = null,Object? icon = null,Object? highlights = null,Object? cameraPreset = null,Object? displayOrder = null,}) {
  return _then(_ExperienceDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,period: null == period ? _self.period : period // ignore: cast_nullable_to_non_nullable
as String,organization: null == organization ? _self.organization : organization // ignore: cast_nullable_to_non_nullable
as String,role: null == role ? _self.role : role // ignore: cast_nullable_to_non_nullable
as String,icon: null == icon ? _self.icon : icon // ignore: cast_nullable_to_non_nullable
as String,highlights: null == highlights ? _self._highlights : highlights // ignore: cast_nullable_to_non_nullable
as List<String>,cameraPreset: null == cameraPreset ? _self.cameraPreset : cameraPreset // ignore: cast_nullable_to_non_nullable
as String,displayOrder: null == displayOrder ? _self.displayOrder : displayOrder // ignore: cast_nullable_to_non_nullable
as int,
  ));
}


}


/// @nodoc
mixin _$SkillDto {

 int get id; String get category; String get name; int get proficiency; String get summary;@JsonKey(name: 'display_order') int get displayOrder;
/// Create a copy of SkillDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$SkillDtoCopyWith<SkillDto> get copyWith => _$SkillDtoCopyWithImpl<SkillDto>(this as SkillDto, _$identity);

  /// Serializes this SkillDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as SkillDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is SkillDto&&(identical(other.id, _this.id) || other.id == _this.id)&&(identical(other.category, _this.category) || other.category == _this.category)&&(identical(other.name, _this.name) || other.name == _this.name)&&(identical(other.proficiency, _this.proficiency) || other.proficiency == _this.proficiency)&&(identical(other.summary, _this.summary) || other.summary == _this.summary)&&(identical(other.displayOrder, _this.displayOrder) || other.displayOrder == _this.displayOrder));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as SkillDto;
  return Object.hash(runtimeType,_this.id,_this.category,_this.name,_this.proficiency,_this.summary,_this.displayOrder);
}

@override
String toString() {
  final _this = this as SkillDto;
  return 'SkillDto(id: ${_this.id}, category: ${_this.category}, name: ${_this.name}, proficiency: ${_this.proficiency}, summary: ${_this.summary}, displayOrder: ${_this.displayOrder})';
}


}

/// @nodoc
abstract mixin class $SkillDtoCopyWith<$Res>  {
  factory $SkillDtoCopyWith(SkillDto value, $Res Function(SkillDto) _then) = _$SkillDtoCopyWithImpl;
@useResult
$Res call({
 int id, String category, String name, int proficiency, String summary,@JsonKey(name: 'display_order') int displayOrder
});




}
/// @nodoc
class _$SkillDtoCopyWithImpl<$Res>
    implements $SkillDtoCopyWith<$Res> {
  _$SkillDtoCopyWithImpl(this._self, this._then);

  final SkillDto _self;
  final $Res Function(SkillDto) _then;

/// Create a copy of SkillDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? id = null,Object? category = null,Object? name = null,Object? proficiency = null,Object? summary = null,Object? displayOrder = null,}) {
  return _then(SkillDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,category: null == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String,name: null == name ? _self.name : name // ignore: cast_nullable_to_non_nullable
as String,proficiency: null == proficiency ? _self.proficiency : proficiency // ignore: cast_nullable_to_non_nullable
as int,summary: null == summary ? _self.summary : summary // ignore: cast_nullable_to_non_nullable
as String,displayOrder: null == displayOrder ? _self.displayOrder : displayOrder // ignore: cast_nullable_to_non_nullable
as int,
  ));
}

}


/// Adds pattern-matching-related methods to [SkillDto].
extension SkillDtoPatterns on SkillDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _SkillDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _SkillDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _SkillDto value)  $default,){
final _that = this;
switch (_that) {
case _SkillDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _SkillDto value)?  $default,){
final _that = this;
switch (_that) {
case _SkillDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( int id,  String category,  String name,  int proficiency,  String summary, @JsonKey(name: 'display_order')  int displayOrder)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _SkillDto() when $default != null:
return $default(_that.id,_that.category,_that.name,_that.proficiency,_that.summary,_that.displayOrder);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( int id,  String category,  String name,  int proficiency,  String summary, @JsonKey(name: 'display_order')  int displayOrder)  $default,) {final _that = this;
switch (_that) {
case _SkillDto():
return $default(_that.id,_that.category,_that.name,_that.proficiency,_that.summary,_that.displayOrder);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( int id,  String category,  String name,  int proficiency,  String summary, @JsonKey(name: 'display_order')  int displayOrder)?  $default,) {final _that = this;
switch (_that) {
case _SkillDto() when $default != null:
return $default(_that.id,_that.category,_that.name,_that.proficiency,_that.summary,_that.displayOrder);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _SkillDto implements SkillDto {
  const _SkillDto({required this.id, required this.category, required this.name, required this.proficiency, this.summary = '', @JsonKey(name: 'display_order') this.displayOrder = 0});
  factory _SkillDto.fromJson(Map<String, dynamic> json) => _$SkillDtoFromJson(json);

@override final  int id;
@override final  String category;
@override final  String name;
@override final  int proficiency;
@override@JsonKey() final  String summary;
@override@JsonKey(name: 'display_order') final  int displayOrder;

/// Create a copy of SkillDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$SkillDtoCopyWith<_SkillDto> get copyWith => __$SkillDtoCopyWithImpl<_SkillDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$SkillDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _SkillDto&&(identical(other.id, id) || other.id == id)&&(identical(other.category, category) || other.category == category)&&(identical(other.name, name) || other.name == name)&&(identical(other.proficiency, proficiency) || other.proficiency == proficiency)&&(identical(other.summary, summary) || other.summary == summary)&&(identical(other.displayOrder, displayOrder) || other.displayOrder == displayOrder));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,id,category,name,proficiency,summary,displayOrder);
}

@override
String toString() {
    return 'SkillDto(id: $id, category: $category, name: $name, proficiency: $proficiency, summary: $summary, displayOrder: $displayOrder)';
}


}

/// @nodoc
abstract mixin class _$SkillDtoCopyWith<$Res> implements $SkillDtoCopyWith<$Res> {
  factory _$SkillDtoCopyWith(_SkillDto value, $Res Function(_SkillDto) _then) = __$SkillDtoCopyWithImpl;
@override @useResult
$Res call({
 int id, String category, String name, int proficiency, String summary,@JsonKey(name: 'display_order') int displayOrder
});




}
/// @nodoc
class __$SkillDtoCopyWithImpl<$Res>
    implements _$SkillDtoCopyWith<$Res> {
  __$SkillDtoCopyWithImpl(this._self, this._then);

  final _SkillDto _self;
  final $Res Function(_SkillDto) _then;

/// Create a copy of SkillDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? id = null,Object? category = null,Object? name = null,Object? proficiency = null,Object? summary = null,Object? displayOrder = null,}) {
  return _then(_SkillDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,category: null == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String,name: null == name ? _self.name : name // ignore: cast_nullable_to_non_nullable
as String,proficiency: null == proficiency ? _self.proficiency : proficiency // ignore: cast_nullable_to_non_nullable
as int,summary: null == summary ? _self.summary : summary // ignore: cast_nullable_to_non_nullable
as String,displayOrder: null == displayOrder ? _self.displayOrder : displayOrder // ignore: cast_nullable_to_non_nullable
as int,
  ));
}


}


/// @nodoc
mixin _$SkillCategoryStatDto {

 String get category;@JsonKey(name: 'skill_count') int get skillCount;@JsonKey(name: 'avg_proficiency') double get avgProficiency;@JsonKey(name: 'max_proficiency') int get maxProficiency;
/// Create a copy of SkillCategoryStatDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$SkillCategoryStatDtoCopyWith<SkillCategoryStatDto> get copyWith => _$SkillCategoryStatDtoCopyWithImpl<SkillCategoryStatDto>(this as SkillCategoryStatDto, _$identity);

  /// Serializes this SkillCategoryStatDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as SkillCategoryStatDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is SkillCategoryStatDto&&(identical(other.category, _this.category) || other.category == _this.category)&&(identical(other.skillCount, _this.skillCount) || other.skillCount == _this.skillCount)&&(identical(other.avgProficiency, _this.avgProficiency) || other.avgProficiency == _this.avgProficiency)&&(identical(other.maxProficiency, _this.maxProficiency) || other.maxProficiency == _this.maxProficiency));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as SkillCategoryStatDto;
  return Object.hash(runtimeType,_this.category,_this.skillCount,_this.avgProficiency,_this.maxProficiency);
}

@override
String toString() {
  final _this = this as SkillCategoryStatDto;
  return 'SkillCategoryStatDto(category: ${_this.category}, skillCount: ${_this.skillCount}, avgProficiency: ${_this.avgProficiency}, maxProficiency: ${_this.maxProficiency})';
}


}

/// @nodoc
abstract mixin class $SkillCategoryStatDtoCopyWith<$Res>  {
  factory $SkillCategoryStatDtoCopyWith(SkillCategoryStatDto value, $Res Function(SkillCategoryStatDto) _then) = _$SkillCategoryStatDtoCopyWithImpl;
@useResult
$Res call({
 String category,@JsonKey(name: 'skill_count') int skillCount,@JsonKey(name: 'avg_proficiency') double avgProficiency,@JsonKey(name: 'max_proficiency') int maxProficiency
});




}
/// @nodoc
class _$SkillCategoryStatDtoCopyWithImpl<$Res>
    implements $SkillCategoryStatDtoCopyWith<$Res> {
  _$SkillCategoryStatDtoCopyWithImpl(this._self, this._then);

  final SkillCategoryStatDto _self;
  final $Res Function(SkillCategoryStatDto) _then;

/// Create a copy of SkillCategoryStatDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? category = null,Object? skillCount = null,Object? avgProficiency = null,Object? maxProficiency = null,}) {
  return _then(SkillCategoryStatDto(
category: null == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String,skillCount: null == skillCount ? _self.skillCount : skillCount // ignore: cast_nullable_to_non_nullable
as int,avgProficiency: null == avgProficiency ? _self.avgProficiency : avgProficiency // ignore: cast_nullable_to_non_nullable
as double,maxProficiency: null == maxProficiency ? _self.maxProficiency : maxProficiency // ignore: cast_nullable_to_non_nullable
as int,
  ));
}

}


/// Adds pattern-matching-related methods to [SkillCategoryStatDto].
extension SkillCategoryStatDtoPatterns on SkillCategoryStatDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _SkillCategoryStatDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _SkillCategoryStatDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _SkillCategoryStatDto value)  $default,){
final _that = this;
switch (_that) {
case _SkillCategoryStatDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _SkillCategoryStatDto value)?  $default,){
final _that = this;
switch (_that) {
case _SkillCategoryStatDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( String category, @JsonKey(name: 'skill_count')  int skillCount, @JsonKey(name: 'avg_proficiency')  double avgProficiency, @JsonKey(name: 'max_proficiency')  int maxProficiency)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _SkillCategoryStatDto() when $default != null:
return $default(_that.category,_that.skillCount,_that.avgProficiency,_that.maxProficiency);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( String category, @JsonKey(name: 'skill_count')  int skillCount, @JsonKey(name: 'avg_proficiency')  double avgProficiency, @JsonKey(name: 'max_proficiency')  int maxProficiency)  $default,) {final _that = this;
switch (_that) {
case _SkillCategoryStatDto():
return $default(_that.category,_that.skillCount,_that.avgProficiency,_that.maxProficiency);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( String category, @JsonKey(name: 'skill_count')  int skillCount, @JsonKey(name: 'avg_proficiency')  double avgProficiency, @JsonKey(name: 'max_proficiency')  int maxProficiency)?  $default,) {final _that = this;
switch (_that) {
case _SkillCategoryStatDto() when $default != null:
return $default(_that.category,_that.skillCount,_that.avgProficiency,_that.maxProficiency);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _SkillCategoryStatDto implements SkillCategoryStatDto {
  const _SkillCategoryStatDto({required this.category, @JsonKey(name: 'skill_count') this.skillCount = 0, @JsonKey(name: 'avg_proficiency') this.avgProficiency = 0.0, @JsonKey(name: 'max_proficiency') this.maxProficiency = 0});
  factory _SkillCategoryStatDto.fromJson(Map<String, dynamic> json) => _$SkillCategoryStatDtoFromJson(json);

@override final  String category;
@override@JsonKey(name: 'skill_count') final  int skillCount;
@override@JsonKey(name: 'avg_proficiency') final  double avgProficiency;
@override@JsonKey(name: 'max_proficiency') final  int maxProficiency;

/// Create a copy of SkillCategoryStatDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$SkillCategoryStatDtoCopyWith<_SkillCategoryStatDto> get copyWith => __$SkillCategoryStatDtoCopyWithImpl<_SkillCategoryStatDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$SkillCategoryStatDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _SkillCategoryStatDto&&(identical(other.category, category) || other.category == category)&&(identical(other.skillCount, skillCount) || other.skillCount == skillCount)&&(identical(other.avgProficiency, avgProficiency) || other.avgProficiency == avgProficiency)&&(identical(other.maxProficiency, maxProficiency) || other.maxProficiency == maxProficiency));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,category,skillCount,avgProficiency,maxProficiency);
}

@override
String toString() {
    return 'SkillCategoryStatDto(category: $category, skillCount: $skillCount, avgProficiency: $avgProficiency, maxProficiency: $maxProficiency)';
}


}

/// @nodoc
abstract mixin class _$SkillCategoryStatDtoCopyWith<$Res> implements $SkillCategoryStatDtoCopyWith<$Res> {
  factory _$SkillCategoryStatDtoCopyWith(_SkillCategoryStatDto value, $Res Function(_SkillCategoryStatDto) _then) = __$SkillCategoryStatDtoCopyWithImpl;
@override @useResult
$Res call({
 String category,@JsonKey(name: 'skill_count') int skillCount,@JsonKey(name: 'avg_proficiency') double avgProficiency,@JsonKey(name: 'max_proficiency') int maxProficiency
});




}
/// @nodoc
class __$SkillCategoryStatDtoCopyWithImpl<$Res>
    implements _$SkillCategoryStatDtoCopyWith<$Res> {
  __$SkillCategoryStatDtoCopyWithImpl(this._self, this._then);

  final _SkillCategoryStatDto _self;
  final $Res Function(_SkillCategoryStatDto) _then;

/// Create a copy of SkillCategoryStatDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? category = null,Object? skillCount = null,Object? avgProficiency = null,Object? maxProficiency = null,}) {
  return _then(_SkillCategoryStatDto(
category: null == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String,skillCount: null == skillCount ? _self.skillCount : skillCount // ignore: cast_nullable_to_non_nullable
as int,avgProficiency: null == avgProficiency ? _self.avgProficiency : avgProficiency // ignore: cast_nullable_to_non_nullable
as double,maxProficiency: null == maxProficiency ? _self.maxProficiency : maxProficiency // ignore: cast_nullable_to_non_nullable
as int,
  ));
}


}


/// @nodoc
mixin _$ResumeAnalyticsDto {

@JsonKey(name: 'total_skills') int get totalSkills;@JsonKey(name: 'total_projects') int get totalProjects;@JsonKey(name: 'highlighted_projects') int get highlightedProjects;@JsonKey(name: 'category_stats') List<SkillCategoryStatDto> get categoryStats;
/// Create a copy of ResumeAnalyticsDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ResumeAnalyticsDtoCopyWith<ResumeAnalyticsDto> get copyWith => _$ResumeAnalyticsDtoCopyWithImpl<ResumeAnalyticsDto>(this as ResumeAnalyticsDto, _$identity);

  /// Serializes this ResumeAnalyticsDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as ResumeAnalyticsDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeAnalyticsDto&&(identical(other.totalSkills, _this.totalSkills) || other.totalSkills == _this.totalSkills)&&(identical(other.totalProjects, _this.totalProjects) || other.totalProjects == _this.totalProjects)&&(identical(other.highlightedProjects, _this.highlightedProjects) || other.highlightedProjects == _this.highlightedProjects)&&const DeepCollectionEquality().equals(other.categoryStats, _this.categoryStats));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as ResumeAnalyticsDto;
  return Object.hash(runtimeType,_this.totalSkills,_this.totalProjects,_this.highlightedProjects,const DeepCollectionEquality().hash(_this.categoryStats));
}

@override
String toString() {
  final _this = this as ResumeAnalyticsDto;
  return 'ResumeAnalyticsDto(totalSkills: ${_this.totalSkills}, totalProjects: ${_this.totalProjects}, highlightedProjects: ${_this.highlightedProjects}, categoryStats: ${_this.categoryStats})';
}


}

/// @nodoc
abstract mixin class $ResumeAnalyticsDtoCopyWith<$Res>  {
  factory $ResumeAnalyticsDtoCopyWith(ResumeAnalyticsDto value, $Res Function(ResumeAnalyticsDto) _then) = _$ResumeAnalyticsDtoCopyWithImpl;
@useResult
$Res call({
@JsonKey(name: 'total_skills') int totalSkills,@JsonKey(name: 'total_projects') int totalProjects,@JsonKey(name: 'highlighted_projects') int highlightedProjects,@JsonKey(name: 'category_stats') List<SkillCategoryStatDto> categoryStats
});




}
/// @nodoc
class _$ResumeAnalyticsDtoCopyWithImpl<$Res>
    implements $ResumeAnalyticsDtoCopyWith<$Res> {
  _$ResumeAnalyticsDtoCopyWithImpl(this._self, this._then);

  final ResumeAnalyticsDto _self;
  final $Res Function(ResumeAnalyticsDto) _then;

/// Create a copy of ResumeAnalyticsDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? totalSkills = null,Object? totalProjects = null,Object? highlightedProjects = null,Object? categoryStats = null,}) {
  return _then(ResumeAnalyticsDto(
totalSkills: null == totalSkills ? _self.totalSkills : totalSkills // ignore: cast_nullable_to_non_nullable
as int,totalProjects: null == totalProjects ? _self.totalProjects : totalProjects // ignore: cast_nullable_to_non_nullable
as int,highlightedProjects: null == highlightedProjects ? _self.highlightedProjects : highlightedProjects // ignore: cast_nullable_to_non_nullable
as int,categoryStats: null == categoryStats ? _self.categoryStats : categoryStats // ignore: cast_nullable_to_non_nullable
as List<SkillCategoryStatDto>,
  ));
}

}


/// Adds pattern-matching-related methods to [ResumeAnalyticsDto].
extension ResumeAnalyticsDtoPatterns on ResumeAnalyticsDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _ResumeAnalyticsDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _ResumeAnalyticsDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _ResumeAnalyticsDto value)  $default,){
final _that = this;
switch (_that) {
case _ResumeAnalyticsDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _ResumeAnalyticsDto value)?  $default,){
final _that = this;
switch (_that) {
case _ResumeAnalyticsDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function(@JsonKey(name: 'total_skills')  int totalSkills, @JsonKey(name: 'total_projects')  int totalProjects, @JsonKey(name: 'highlighted_projects')  int highlightedProjects, @JsonKey(name: 'category_stats')  List<SkillCategoryStatDto> categoryStats)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _ResumeAnalyticsDto() when $default != null:
return $default(_that.totalSkills,_that.totalProjects,_that.highlightedProjects,_that.categoryStats);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function(@JsonKey(name: 'total_skills')  int totalSkills, @JsonKey(name: 'total_projects')  int totalProjects, @JsonKey(name: 'highlighted_projects')  int highlightedProjects, @JsonKey(name: 'category_stats')  List<SkillCategoryStatDto> categoryStats)  $default,) {final _that = this;
switch (_that) {
case _ResumeAnalyticsDto():
return $default(_that.totalSkills,_that.totalProjects,_that.highlightedProjects,_that.categoryStats);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function(@JsonKey(name: 'total_skills')  int totalSkills, @JsonKey(name: 'total_projects')  int totalProjects, @JsonKey(name: 'highlighted_projects')  int highlightedProjects, @JsonKey(name: 'category_stats')  List<SkillCategoryStatDto> categoryStats)?  $default,) {final _that = this;
switch (_that) {
case _ResumeAnalyticsDto() when $default != null:
return $default(_that.totalSkills,_that.totalProjects,_that.highlightedProjects,_that.categoryStats);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _ResumeAnalyticsDto implements ResumeAnalyticsDto {
  const _ResumeAnalyticsDto({@JsonKey(name: 'total_skills') this.totalSkills = 0, @JsonKey(name: 'total_projects') this.totalProjects = 0, @JsonKey(name: 'highlighted_projects') this.highlightedProjects = 0, @JsonKey(name: 'category_stats')  List<SkillCategoryStatDto> categoryStats = const <SkillCategoryStatDto>[]}): _categoryStats = categoryStats;
  factory _ResumeAnalyticsDto.fromJson(Map<String, dynamic> json) => _$ResumeAnalyticsDtoFromJson(json);

@override@JsonKey(name: 'total_skills') final  int totalSkills;
@override@JsonKey(name: 'total_projects') final  int totalProjects;
@override@JsonKey(name: 'highlighted_projects') final  int highlightedProjects;
 final  List<SkillCategoryStatDto> _categoryStats;
@override@JsonKey(name: 'category_stats') List<SkillCategoryStatDto> get categoryStats {
  if (_categoryStats is EqualUnmodifiableListView) return _categoryStats;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_categoryStats);
}


/// Create a copy of ResumeAnalyticsDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$ResumeAnalyticsDtoCopyWith<_ResumeAnalyticsDto> get copyWith => __$ResumeAnalyticsDtoCopyWithImpl<_ResumeAnalyticsDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$ResumeAnalyticsDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _ResumeAnalyticsDto&&(identical(other.totalSkills, totalSkills) || other.totalSkills == totalSkills)&&(identical(other.totalProjects, totalProjects) || other.totalProjects == totalProjects)&&(identical(other.highlightedProjects, highlightedProjects) || other.highlightedProjects == highlightedProjects)&&const DeepCollectionEquality().equals(other.categoryStats, _categoryStats));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,totalSkills,totalProjects,highlightedProjects,const DeepCollectionEquality().hash(_categoryStats));
}

@override
String toString() {
    return 'ResumeAnalyticsDto(totalSkills: $totalSkills, totalProjects: $totalProjects, highlightedProjects: $highlightedProjects, categoryStats: $categoryStats)';
}


}

/// @nodoc
abstract mixin class _$ResumeAnalyticsDtoCopyWith<$Res> implements $ResumeAnalyticsDtoCopyWith<$Res> {
  factory _$ResumeAnalyticsDtoCopyWith(_ResumeAnalyticsDto value, $Res Function(_ResumeAnalyticsDto) _then) = __$ResumeAnalyticsDtoCopyWithImpl;
@override @useResult
$Res call({
@JsonKey(name: 'total_skills') int totalSkills,@JsonKey(name: 'total_projects') int totalProjects,@JsonKey(name: 'highlighted_projects') int highlightedProjects,@JsonKey(name: 'category_stats') List<SkillCategoryStatDto> categoryStats
});




}
/// @nodoc
class __$ResumeAnalyticsDtoCopyWithImpl<$Res>
    implements _$ResumeAnalyticsDtoCopyWith<$Res> {
  __$ResumeAnalyticsDtoCopyWithImpl(this._self, this._then);

  final _ResumeAnalyticsDto _self;
  final $Res Function(_ResumeAnalyticsDto) _then;

/// Create a copy of ResumeAnalyticsDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? totalSkills = null,Object? totalProjects = null,Object? highlightedProjects = null,Object? categoryStats = null,}) {
  return _then(_ResumeAnalyticsDto(
totalSkills: null == totalSkills ? _self.totalSkills : totalSkills // ignore: cast_nullable_to_non_nullable
as int,totalProjects: null == totalProjects ? _self.totalProjects : totalProjects // ignore: cast_nullable_to_non_nullable
as int,highlightedProjects: null == highlightedProjects ? _self.highlightedProjects : highlightedProjects // ignore: cast_nullable_to_non_nullable
as int,categoryStats: null == categoryStats ? _self._categoryStats : categoryStats // ignore: cast_nullable_to_non_nullable
as List<SkillCategoryStatDto>,
  ));
}


}


/// @nodoc
mixin _$ProjectDto {

 int get id; String get slug; String get title; String get subtitle; String get category; String get summary; String get content;@JsonKey(name: 'cover_url') String? get coverUrl;@JsonKey(name: 'tech_stack') List<String> get techStack;@JsonKey(name: 'repo_url') String? get repoUrl;@JsonKey(name: 'demo_url') String? get demoUrl; bool get highlight;@JsonKey(name: 'display_order') int get displayOrder;
/// Create a copy of ProjectDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ProjectDtoCopyWith<ProjectDto> get copyWith => _$ProjectDtoCopyWithImpl<ProjectDto>(this as ProjectDto, _$identity);

  /// Serializes this ProjectDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as ProjectDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is ProjectDto&&(identical(other.id, _this.id) || other.id == _this.id)&&(identical(other.slug, _this.slug) || other.slug == _this.slug)&&(identical(other.title, _this.title) || other.title == _this.title)&&(identical(other.subtitle, _this.subtitle) || other.subtitle == _this.subtitle)&&(identical(other.category, _this.category) || other.category == _this.category)&&(identical(other.summary, _this.summary) || other.summary == _this.summary)&&(identical(other.content, _this.content) || other.content == _this.content)&&(identical(other.coverUrl, _this.coverUrl) || other.coverUrl == _this.coverUrl)&&const DeepCollectionEquality().equals(other.techStack, _this.techStack)&&(identical(other.repoUrl, _this.repoUrl) || other.repoUrl == _this.repoUrl)&&(identical(other.demoUrl, _this.demoUrl) || other.demoUrl == _this.demoUrl)&&(identical(other.highlight, _this.highlight) || other.highlight == _this.highlight)&&(identical(other.displayOrder, _this.displayOrder) || other.displayOrder == _this.displayOrder));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as ProjectDto;
  return Object.hash(runtimeType,_this.id,_this.slug,_this.title,_this.subtitle,_this.category,_this.summary,_this.content,_this.coverUrl,const DeepCollectionEquality().hash(_this.techStack),_this.repoUrl,_this.demoUrl,_this.highlight,_this.displayOrder);
}

@override
String toString() {
  final _this = this as ProjectDto;
  return 'ProjectDto(id: ${_this.id}, slug: ${_this.slug}, title: ${_this.title}, subtitle: ${_this.subtitle}, category: ${_this.category}, summary: ${_this.summary}, content: ${_this.content}, coverUrl: ${_this.coverUrl}, techStack: ${_this.techStack}, repoUrl: ${_this.repoUrl}, demoUrl: ${_this.demoUrl}, highlight: ${_this.highlight}, displayOrder: ${_this.displayOrder})';
}


}

/// @nodoc
abstract mixin class $ProjectDtoCopyWith<$Res>  {
  factory $ProjectDtoCopyWith(ProjectDto value, $Res Function(ProjectDto) _then) = _$ProjectDtoCopyWithImpl;
@useResult
$Res call({
 int id, String slug, String title, String subtitle, String category, String summary, String content,@JsonKey(name: 'cover_url') String? coverUrl,@JsonKey(name: 'tech_stack') List<String> techStack,@JsonKey(name: 'repo_url') String? repoUrl,@JsonKey(name: 'demo_url') String? demoUrl, bool highlight,@JsonKey(name: 'display_order') int displayOrder
});




}
/// @nodoc
class _$ProjectDtoCopyWithImpl<$Res>
    implements $ProjectDtoCopyWith<$Res> {
  _$ProjectDtoCopyWithImpl(this._self, this._then);

  final ProjectDto _self;
  final $Res Function(ProjectDto) _then;

/// Create a copy of ProjectDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? id = null,Object? slug = null,Object? title = null,Object? subtitle = null,Object? category = null,Object? summary = null,Object? content = null,Object? coverUrl = freezed,Object? techStack = null,Object? repoUrl = freezed,Object? demoUrl = freezed,Object? highlight = null,Object? displayOrder = null,}) {
  return _then(ProjectDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,slug: null == slug ? _self.slug : slug // ignore: cast_nullable_to_non_nullable
as String,title: null == title ? _self.title : title // ignore: cast_nullable_to_non_nullable
as String,subtitle: null == subtitle ? _self.subtitle : subtitle // ignore: cast_nullable_to_non_nullable
as String,category: null == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String,summary: null == summary ? _self.summary : summary // ignore: cast_nullable_to_non_nullable
as String,content: null == content ? _self.content : content // ignore: cast_nullable_to_non_nullable
as String,coverUrl: freezed == coverUrl ? _self.coverUrl : coverUrl // ignore: cast_nullable_to_non_nullable
as String?,techStack: null == techStack ? _self.techStack : techStack // ignore: cast_nullable_to_non_nullable
as List<String>,repoUrl: freezed == repoUrl ? _self.repoUrl : repoUrl // ignore: cast_nullable_to_non_nullable
as String?,demoUrl: freezed == demoUrl ? _self.demoUrl : demoUrl // ignore: cast_nullable_to_non_nullable
as String?,highlight: null == highlight ? _self.highlight : highlight // ignore: cast_nullable_to_non_nullable
as bool,displayOrder: null == displayOrder ? _self.displayOrder : displayOrder // ignore: cast_nullable_to_non_nullable
as int,
  ));
}

}


/// Adds pattern-matching-related methods to [ProjectDto].
extension ProjectDtoPatterns on ProjectDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _ProjectDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _ProjectDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _ProjectDto value)  $default,){
final _that = this;
switch (_that) {
case _ProjectDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _ProjectDto value)?  $default,){
final _that = this;
switch (_that) {
case _ProjectDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( int id,  String slug,  String title,  String subtitle,  String category,  String summary,  String content, @JsonKey(name: 'cover_url')  String? coverUrl, @JsonKey(name: 'tech_stack')  List<String> techStack, @JsonKey(name: 'repo_url')  String? repoUrl, @JsonKey(name: 'demo_url')  String? demoUrl,  bool highlight, @JsonKey(name: 'display_order')  int displayOrder)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _ProjectDto() when $default != null:
return $default(_that.id,_that.slug,_that.title,_that.subtitle,_that.category,_that.summary,_that.content,_that.coverUrl,_that.techStack,_that.repoUrl,_that.demoUrl,_that.highlight,_that.displayOrder);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( int id,  String slug,  String title,  String subtitle,  String category,  String summary,  String content, @JsonKey(name: 'cover_url')  String? coverUrl, @JsonKey(name: 'tech_stack')  List<String> techStack, @JsonKey(name: 'repo_url')  String? repoUrl, @JsonKey(name: 'demo_url')  String? demoUrl,  bool highlight, @JsonKey(name: 'display_order')  int displayOrder)  $default,) {final _that = this;
switch (_that) {
case _ProjectDto():
return $default(_that.id,_that.slug,_that.title,_that.subtitle,_that.category,_that.summary,_that.content,_that.coverUrl,_that.techStack,_that.repoUrl,_that.demoUrl,_that.highlight,_that.displayOrder);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( int id,  String slug,  String title,  String subtitle,  String category,  String summary,  String content, @JsonKey(name: 'cover_url')  String? coverUrl, @JsonKey(name: 'tech_stack')  List<String> techStack, @JsonKey(name: 'repo_url')  String? repoUrl, @JsonKey(name: 'demo_url')  String? demoUrl,  bool highlight, @JsonKey(name: 'display_order')  int displayOrder)?  $default,) {final _that = this;
switch (_that) {
case _ProjectDto() when $default != null:
return $default(_that.id,_that.slug,_that.title,_that.subtitle,_that.category,_that.summary,_that.content,_that.coverUrl,_that.techStack,_that.repoUrl,_that.demoUrl,_that.highlight,_that.displayOrder);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _ProjectDto implements ProjectDto {
  const _ProjectDto({required this.id, required this.slug, required this.title, this.subtitle = '', this.category = '全栈架构', required this.summary, this.content = '', @JsonKey(name: 'cover_url') this.coverUrl, @JsonKey(name: 'tech_stack')  List<String> techStack = const <String>[], @JsonKey(name: 'repo_url') this.repoUrl, @JsonKey(name: 'demo_url') this.demoUrl, this.highlight = false, @JsonKey(name: 'display_order') this.displayOrder = 0}): _techStack = techStack;
  factory _ProjectDto.fromJson(Map<String, dynamic> json) => _$ProjectDtoFromJson(json);

@override final  int id;
@override final  String slug;
@override final  String title;
@override@JsonKey() final  String subtitle;
@override@JsonKey() final  String category;
@override final  String summary;
@override@JsonKey() final  String content;
@override@JsonKey(name: 'cover_url') final  String? coverUrl;
 final  List<String> _techStack;
@override@JsonKey(name: 'tech_stack') List<String> get techStack {
  if (_techStack is EqualUnmodifiableListView) return _techStack;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_techStack);
}

@override@JsonKey(name: 'repo_url') final  String? repoUrl;
@override@JsonKey(name: 'demo_url') final  String? demoUrl;
@override@JsonKey() final  bool highlight;
@override@JsonKey(name: 'display_order') final  int displayOrder;

/// Create a copy of ProjectDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$ProjectDtoCopyWith<_ProjectDto> get copyWith => __$ProjectDtoCopyWithImpl<_ProjectDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$ProjectDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _ProjectDto&&(identical(other.id, id) || other.id == id)&&(identical(other.slug, slug) || other.slug == slug)&&(identical(other.title, title) || other.title == title)&&(identical(other.subtitle, subtitle) || other.subtitle == subtitle)&&(identical(other.category, category) || other.category == category)&&(identical(other.summary, summary) || other.summary == summary)&&(identical(other.content, content) || other.content == content)&&(identical(other.coverUrl, coverUrl) || other.coverUrl == coverUrl)&&const DeepCollectionEquality().equals(other.techStack, _techStack)&&(identical(other.repoUrl, repoUrl) || other.repoUrl == repoUrl)&&(identical(other.demoUrl, demoUrl) || other.demoUrl == demoUrl)&&(identical(other.highlight, highlight) || other.highlight == highlight)&&(identical(other.displayOrder, displayOrder) || other.displayOrder == displayOrder));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,id,slug,title,subtitle,category,summary,content,coverUrl,const DeepCollectionEquality().hash(_techStack),repoUrl,demoUrl,highlight,displayOrder);
}

@override
String toString() {
    return 'ProjectDto(id: $id, slug: $slug, title: $title, subtitle: $subtitle, category: $category, summary: $summary, content: $content, coverUrl: $coverUrl, techStack: $techStack, repoUrl: $repoUrl, demoUrl: $demoUrl, highlight: $highlight, displayOrder: $displayOrder)';
}


}

/// @nodoc
abstract mixin class _$ProjectDtoCopyWith<$Res> implements $ProjectDtoCopyWith<$Res> {
  factory _$ProjectDtoCopyWith(_ProjectDto value, $Res Function(_ProjectDto) _then) = __$ProjectDtoCopyWithImpl;
@override @useResult
$Res call({
 int id, String slug, String title, String subtitle, String category, String summary, String content,@JsonKey(name: 'cover_url') String? coverUrl,@JsonKey(name: 'tech_stack') List<String> techStack,@JsonKey(name: 'repo_url') String? repoUrl,@JsonKey(name: 'demo_url') String? demoUrl, bool highlight,@JsonKey(name: 'display_order') int displayOrder
});




}
/// @nodoc
class __$ProjectDtoCopyWithImpl<$Res>
    implements _$ProjectDtoCopyWith<$Res> {
  __$ProjectDtoCopyWithImpl(this._self, this._then);

  final _ProjectDto _self;
  final $Res Function(_ProjectDto) _then;

/// Create a copy of ProjectDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? id = null,Object? slug = null,Object? title = null,Object? subtitle = null,Object? category = null,Object? summary = null,Object? content = null,Object? coverUrl = freezed,Object? techStack = null,Object? repoUrl = freezed,Object? demoUrl = freezed,Object? highlight = null,Object? displayOrder = null,}) {
  return _then(_ProjectDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,slug: null == slug ? _self.slug : slug // ignore: cast_nullable_to_non_nullable
as String,title: null == title ? _self.title : title // ignore: cast_nullable_to_non_nullable
as String,subtitle: null == subtitle ? _self.subtitle : subtitle // ignore: cast_nullable_to_non_nullable
as String,category: null == category ? _self.category : category // ignore: cast_nullable_to_non_nullable
as String,summary: null == summary ? _self.summary : summary // ignore: cast_nullable_to_non_nullable
as String,content: null == content ? _self.content : content // ignore: cast_nullable_to_non_nullable
as String,coverUrl: freezed == coverUrl ? _self.coverUrl : coverUrl // ignore: cast_nullable_to_non_nullable
as String?,techStack: null == techStack ? _self._techStack : techStack // ignore: cast_nullable_to_non_nullable
as List<String>,repoUrl: freezed == repoUrl ? _self.repoUrl : repoUrl // ignore: cast_nullable_to_non_nullable
as String?,demoUrl: freezed == demoUrl ? _self.demoUrl : demoUrl // ignore: cast_nullable_to_non_nullable
as String?,highlight: null == highlight ? _self.highlight : highlight // ignore: cast_nullable_to_non_nullable
as bool,displayOrder: null == displayOrder ? _self.displayOrder : displayOrder // ignore: cast_nullable_to_non_nullable
as int,
  ));
}


}


/// @nodoc
mixin _$ResumeBundleDto {

 ProfileDto get profile; List<ExperienceDto> get experiences; List<SkillDto> get skills; List<ProjectDto> get projects;
/// Create a copy of ResumeBundleDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ResumeBundleDtoCopyWith<ResumeBundleDto> get copyWith => _$ResumeBundleDtoCopyWithImpl<ResumeBundleDto>(this as ResumeBundleDto, _$identity);

  /// Serializes this ResumeBundleDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as ResumeBundleDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is ResumeBundleDto&&(identical(other.profile, _this.profile) || other.profile == _this.profile)&&const DeepCollectionEquality().equals(other.experiences, _this.experiences)&&const DeepCollectionEquality().equals(other.skills, _this.skills)&&const DeepCollectionEquality().equals(other.projects, _this.projects));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as ResumeBundleDto;
  return Object.hash(runtimeType,_this.profile,const DeepCollectionEquality().hash(_this.experiences),const DeepCollectionEquality().hash(_this.skills),const DeepCollectionEquality().hash(_this.projects));
}

@override
String toString() {
  final _this = this as ResumeBundleDto;
  return 'ResumeBundleDto(profile: ${_this.profile}, experiences: ${_this.experiences}, skills: ${_this.skills}, projects: ${_this.projects})';
}


}

/// @nodoc
abstract mixin class $ResumeBundleDtoCopyWith<$Res>  {
  factory $ResumeBundleDtoCopyWith(ResumeBundleDto value, $Res Function(ResumeBundleDto) _then) = _$ResumeBundleDtoCopyWithImpl;
@useResult
$Res call({
 ProfileDto profile, List<ExperienceDto> experiences, List<SkillDto> skills, List<ProjectDto> projects
});


$ProfileDtoCopyWith<$Res> get profile;

}
/// @nodoc
class _$ResumeBundleDtoCopyWithImpl<$Res>
    implements $ResumeBundleDtoCopyWith<$Res> {
  _$ResumeBundleDtoCopyWithImpl(this._self, this._then);

  final ResumeBundleDto _self;
  final $Res Function(ResumeBundleDto) _then;

/// Create a copy of ResumeBundleDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? profile = null,Object? experiences = null,Object? skills = null,Object? projects = null,}) {
  return _then(ResumeBundleDto(
profile: null == profile ? _self.profile : profile // ignore: cast_nullable_to_non_nullable
as ProfileDto,experiences: null == experiences ? _self.experiences : experiences // ignore: cast_nullable_to_non_nullable
as List<ExperienceDto>,skills: null == skills ? _self.skills : skills // ignore: cast_nullable_to_non_nullable
as List<SkillDto>,projects: null == projects ? _self.projects : projects // ignore: cast_nullable_to_non_nullable
as List<ProjectDto>,
  ));
}
/// Create a copy of ResumeBundleDto
/// with the given fields replaced by the non-null parameter values.
@override
@pragma('vm:prefer-inline')
$ProfileDtoCopyWith<$Res> get profile {
  
  return $ProfileDtoCopyWith<$Res>(_self.profile, (value) {
    return _then(_self.copyWith(profile: value));
  });
}
}


/// Adds pattern-matching-related methods to [ResumeBundleDto].
extension ResumeBundleDtoPatterns on ResumeBundleDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _ResumeBundleDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _ResumeBundleDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _ResumeBundleDto value)  $default,){
final _that = this;
switch (_that) {
case _ResumeBundleDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _ResumeBundleDto value)?  $default,){
final _that = this;
switch (_that) {
case _ResumeBundleDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( ProfileDto profile,  List<ExperienceDto> experiences,  List<SkillDto> skills,  List<ProjectDto> projects)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _ResumeBundleDto() when $default != null:
return $default(_that.profile,_that.experiences,_that.skills,_that.projects);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( ProfileDto profile,  List<ExperienceDto> experiences,  List<SkillDto> skills,  List<ProjectDto> projects)  $default,) {final _that = this;
switch (_that) {
case _ResumeBundleDto():
return $default(_that.profile,_that.experiences,_that.skills,_that.projects);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( ProfileDto profile,  List<ExperienceDto> experiences,  List<SkillDto> skills,  List<ProjectDto> projects)?  $default,) {final _that = this;
switch (_that) {
case _ResumeBundleDto() when $default != null:
return $default(_that.profile,_that.experiences,_that.skills,_that.projects);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _ResumeBundleDto implements ResumeBundleDto {
  const _ResumeBundleDto({required this.profile,  List<ExperienceDto> experiences = const <ExperienceDto>[],  List<SkillDto> skills = const <SkillDto>[],  List<ProjectDto> projects = const <ProjectDto>[]}): _experiences = experiences,_skills = skills,_projects = projects;
  factory _ResumeBundleDto.fromJson(Map<String, dynamic> json) => _$ResumeBundleDtoFromJson(json);

@override final  ProfileDto profile;
 final  List<ExperienceDto> _experiences;
@override@JsonKey() List<ExperienceDto> get experiences {
  if (_experiences is EqualUnmodifiableListView) return _experiences;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_experiences);
}

 final  List<SkillDto> _skills;
@override@JsonKey() List<SkillDto> get skills {
  if (_skills is EqualUnmodifiableListView) return _skills;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_skills);
}

 final  List<ProjectDto> _projects;
@override@JsonKey() List<ProjectDto> get projects {
  if (_projects is EqualUnmodifiableListView) return _projects;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_projects);
}


/// Create a copy of ResumeBundleDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$ResumeBundleDtoCopyWith<_ResumeBundleDto> get copyWith => __$ResumeBundleDtoCopyWithImpl<_ResumeBundleDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$ResumeBundleDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _ResumeBundleDto&&(identical(other.profile, profile) || other.profile == profile)&&const DeepCollectionEquality().equals(other.experiences, _experiences)&&const DeepCollectionEquality().equals(other.skills, _skills)&&const DeepCollectionEquality().equals(other.projects, _projects));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,profile,const DeepCollectionEquality().hash(_experiences),const DeepCollectionEquality().hash(_skills),const DeepCollectionEquality().hash(_projects));
}

@override
String toString() {
    return 'ResumeBundleDto(profile: $profile, experiences: $experiences, skills: $skills, projects: $projects)';
}


}

/// @nodoc
abstract mixin class _$ResumeBundleDtoCopyWith<$Res> implements $ResumeBundleDtoCopyWith<$Res> {
  factory _$ResumeBundleDtoCopyWith(_ResumeBundleDto value, $Res Function(_ResumeBundleDto) _then) = __$ResumeBundleDtoCopyWithImpl;
@override @useResult
$Res call({
 ProfileDto profile, List<ExperienceDto> experiences, List<SkillDto> skills, List<ProjectDto> projects
});


@override $ProfileDtoCopyWith<$Res> get profile;

}
/// @nodoc
class __$ResumeBundleDtoCopyWithImpl<$Res>
    implements _$ResumeBundleDtoCopyWith<$Res> {
  __$ResumeBundleDtoCopyWithImpl(this._self, this._then);

  final _ResumeBundleDto _self;
  final $Res Function(_ResumeBundleDto) _then;

/// Create a copy of ResumeBundleDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? profile = null,Object? experiences = null,Object? skills = null,Object? projects = null,}) {
  return _then(_ResumeBundleDto(
profile: null == profile ? _self.profile : profile // ignore: cast_nullable_to_non_nullable
as ProfileDto,experiences: null == experiences ? _self._experiences : experiences // ignore: cast_nullable_to_non_nullable
as List<ExperienceDto>,skills: null == skills ? _self._skills : skills // ignore: cast_nullable_to_non_nullable
as List<SkillDto>,projects: null == projects ? _self._projects : projects // ignore: cast_nullable_to_non_nullable
as List<ProjectDto>,
  ));
}

/// Create a copy of ResumeBundleDto
/// with the given fields replaced by the non-null parameter values.
@override
@pragma('vm:prefer-inline')
$ProfileDtoCopyWith<$Res> get profile {
  
  return $ProfileDtoCopyWith<$Res>(_self.profile, (value) {
    return _then(_self.copyWith(profile: value));
  });
}
}


/// @nodoc
mixin _$VisitorMessageDto {

 int get id;@JsonKey(name: 'visitor_name') String get visitorName; String? get company; String? get role; String? get contact;@JsonKey(name: 'message_type') String get messageType; String get content; bool get approved;@JsonKey(name: 'created_at') DateTime? get createdAt;
/// Create a copy of VisitorMessageDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$VisitorMessageDtoCopyWith<VisitorMessageDto> get copyWith => _$VisitorMessageDtoCopyWithImpl<VisitorMessageDto>(this as VisitorMessageDto, _$identity);

  /// Serializes this VisitorMessageDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as VisitorMessageDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is VisitorMessageDto&&(identical(other.id, _this.id) || other.id == _this.id)&&(identical(other.visitorName, _this.visitorName) || other.visitorName == _this.visitorName)&&(identical(other.company, _this.company) || other.company == _this.company)&&(identical(other.role, _this.role) || other.role == _this.role)&&(identical(other.contact, _this.contact) || other.contact == _this.contact)&&(identical(other.messageType, _this.messageType) || other.messageType == _this.messageType)&&(identical(other.content, _this.content) || other.content == _this.content)&&(identical(other.approved, _this.approved) || other.approved == _this.approved)&&(identical(other.createdAt, _this.createdAt) || other.createdAt == _this.createdAt));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as VisitorMessageDto;
  return Object.hash(runtimeType,_this.id,_this.visitorName,_this.company,_this.role,_this.contact,_this.messageType,_this.content,_this.approved,_this.createdAt);
}

@override
String toString() {
  final _this = this as VisitorMessageDto;
  return 'VisitorMessageDto(id: ${_this.id}, visitorName: ${_this.visitorName}, company: ${_this.company}, role: ${_this.role}, contact: ${_this.contact}, messageType: ${_this.messageType}, content: ${_this.content}, approved: ${_this.approved}, createdAt: ${_this.createdAt})';
}


}

/// @nodoc
abstract mixin class $VisitorMessageDtoCopyWith<$Res>  {
  factory $VisitorMessageDtoCopyWith(VisitorMessageDto value, $Res Function(VisitorMessageDto) _then) = _$VisitorMessageDtoCopyWithImpl;
@useResult
$Res call({
 int id,@JsonKey(name: 'visitor_name') String visitorName, String? company, String? role, String? contact,@JsonKey(name: 'message_type') String messageType, String content, bool approved,@JsonKey(name: 'created_at') DateTime? createdAt
});




}
/// @nodoc
class _$VisitorMessageDtoCopyWithImpl<$Res>
    implements $VisitorMessageDtoCopyWith<$Res> {
  _$VisitorMessageDtoCopyWithImpl(this._self, this._then);

  final VisitorMessageDto _self;
  final $Res Function(VisitorMessageDto) _then;

/// Create a copy of VisitorMessageDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? id = null,Object? visitorName = null,Object? company = freezed,Object? role = freezed,Object? contact = freezed,Object? messageType = null,Object? content = null,Object? approved = null,Object? createdAt = freezed,}) {
  return _then(VisitorMessageDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,visitorName: null == visitorName ? _self.visitorName : visitorName // ignore: cast_nullable_to_non_nullable
as String,company: freezed == company ? _self.company : company // ignore: cast_nullable_to_non_nullable
as String?,role: freezed == role ? _self.role : role // ignore: cast_nullable_to_non_nullable
as String?,contact: freezed == contact ? _self.contact : contact // ignore: cast_nullable_to_non_nullable
as String?,messageType: null == messageType ? _self.messageType : messageType // ignore: cast_nullable_to_non_nullable
as String,content: null == content ? _self.content : content // ignore: cast_nullable_to_non_nullable
as String,approved: null == approved ? _self.approved : approved // ignore: cast_nullable_to_non_nullable
as bool,createdAt: freezed == createdAt ? _self.createdAt : createdAt // ignore: cast_nullable_to_non_nullable
as DateTime?,
  ));
}

}


/// Adds pattern-matching-related methods to [VisitorMessageDto].
extension VisitorMessageDtoPatterns on VisitorMessageDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _VisitorMessageDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _VisitorMessageDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _VisitorMessageDto value)  $default,){
final _that = this;
switch (_that) {
case _VisitorMessageDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _VisitorMessageDto value)?  $default,){
final _that = this;
switch (_that) {
case _VisitorMessageDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( int id, @JsonKey(name: 'visitor_name')  String visitorName,  String? company,  String? role,  String? contact, @JsonKey(name: 'message_type')  String messageType,  String content,  bool approved, @JsonKey(name: 'created_at')  DateTime? createdAt)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _VisitorMessageDto() when $default != null:
return $default(_that.id,_that.visitorName,_that.company,_that.role,_that.contact,_that.messageType,_that.content,_that.approved,_that.createdAt);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( int id, @JsonKey(name: 'visitor_name')  String visitorName,  String? company,  String? role,  String? contact, @JsonKey(name: 'message_type')  String messageType,  String content,  bool approved, @JsonKey(name: 'created_at')  DateTime? createdAt)  $default,) {final _that = this;
switch (_that) {
case _VisitorMessageDto():
return $default(_that.id,_that.visitorName,_that.company,_that.role,_that.contact,_that.messageType,_that.content,_that.approved,_that.createdAt);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( int id, @JsonKey(name: 'visitor_name')  String visitorName,  String? company,  String? role,  String? contact, @JsonKey(name: 'message_type')  String messageType,  String content,  bool approved, @JsonKey(name: 'created_at')  DateTime? createdAt)?  $default,) {final _that = this;
switch (_that) {
case _VisitorMessageDto() when $default != null:
return $default(_that.id,_that.visitorName,_that.company,_that.role,_that.contact,_that.messageType,_that.content,_that.approved,_that.createdAt);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _VisitorMessageDto implements VisitorMessageDto {
  const _VisitorMessageDto({required this.id, @JsonKey(name: 'visitor_name') required this.visitorName, this.company, this.role, this.contact, @JsonKey(name: 'message_type') this.messageType = 'GUESTBOOK', required this.content, this.approved = true, @JsonKey(name: 'created_at') this.createdAt});
  factory _VisitorMessageDto.fromJson(Map<String, dynamic> json) => _$VisitorMessageDtoFromJson(json);

@override final  int id;
@override@JsonKey(name: 'visitor_name') final  String visitorName;
@override final  String? company;
@override final  String? role;
@override final  String? contact;
@override@JsonKey(name: 'message_type') final  String messageType;
@override final  String content;
@override@JsonKey() final  bool approved;
@override@JsonKey(name: 'created_at') final  DateTime? createdAt;

/// Create a copy of VisitorMessageDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$VisitorMessageDtoCopyWith<_VisitorMessageDto> get copyWith => __$VisitorMessageDtoCopyWithImpl<_VisitorMessageDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$VisitorMessageDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _VisitorMessageDto&&(identical(other.id, id) || other.id == id)&&(identical(other.visitorName, visitorName) || other.visitorName == visitorName)&&(identical(other.company, company) || other.company == company)&&(identical(other.role, role) || other.role == role)&&(identical(other.contact, contact) || other.contact == contact)&&(identical(other.messageType, messageType) || other.messageType == messageType)&&(identical(other.content, content) || other.content == content)&&(identical(other.approved, approved) || other.approved == approved)&&(identical(other.createdAt, createdAt) || other.createdAt == createdAt));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,id,visitorName,company,role,contact,messageType,content,approved,createdAt);
}

@override
String toString() {
    return 'VisitorMessageDto(id: $id, visitorName: $visitorName, company: $company, role: $role, contact: $contact, messageType: $messageType, content: $content, approved: $approved, createdAt: $createdAt)';
}


}

/// @nodoc
abstract mixin class _$VisitorMessageDtoCopyWith<$Res> implements $VisitorMessageDtoCopyWith<$Res> {
  factory _$VisitorMessageDtoCopyWith(_VisitorMessageDto value, $Res Function(_VisitorMessageDto) _then) = __$VisitorMessageDtoCopyWithImpl;
@override @useResult
$Res call({
 int id,@JsonKey(name: 'visitor_name') String visitorName, String? company, String? role, String? contact,@JsonKey(name: 'message_type') String messageType, String content, bool approved,@JsonKey(name: 'created_at') DateTime? createdAt
});




}
/// @nodoc
class __$VisitorMessageDtoCopyWithImpl<$Res>
    implements _$VisitorMessageDtoCopyWith<$Res> {
  __$VisitorMessageDtoCopyWithImpl(this._self, this._then);

  final _VisitorMessageDto _self;
  final $Res Function(_VisitorMessageDto) _then;

/// Create a copy of VisitorMessageDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? id = null,Object? visitorName = null,Object? company = freezed,Object? role = freezed,Object? contact = freezed,Object? messageType = null,Object? content = null,Object? approved = null,Object? createdAt = freezed,}) {
  return _then(_VisitorMessageDto(
id: null == id ? _self.id : id // ignore: cast_nullable_to_non_nullable
as int,visitorName: null == visitorName ? _self.visitorName : visitorName // ignore: cast_nullable_to_non_nullable
as String,company: freezed == company ? _self.company : company // ignore: cast_nullable_to_non_nullable
as String?,role: freezed == role ? _self.role : role // ignore: cast_nullable_to_non_nullable
as String?,contact: freezed == contact ? _self.contact : contact // ignore: cast_nullable_to_non_nullable
as String?,messageType: null == messageType ? _self.messageType : messageType // ignore: cast_nullable_to_non_nullable
as String,content: null == content ? _self.content : content // ignore: cast_nullable_to_non_nullable
as String,approved: null == approved ? _self.approved : approved // ignore: cast_nullable_to_non_nullable
as bool,createdAt: freezed == createdAt ? _self.createdAt : createdAt // ignore: cast_nullable_to_non_nullable
as DateTime?,
  ));
}


}


/// @nodoc
mixin _$SubmitVisitorMessageRequest {

@JsonKey(name: 'visitor_name') String get visitorName; String? get company; String? get role; String? get contact;@JsonKey(name: 'message_type') String get messageType; String get content;
/// Create a copy of SubmitVisitorMessageRequest
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$SubmitVisitorMessageRequestCopyWith<SubmitVisitorMessageRequest> get copyWith => _$SubmitVisitorMessageRequestCopyWithImpl<SubmitVisitorMessageRequest>(this as SubmitVisitorMessageRequest, _$identity);

  /// Serializes this SubmitVisitorMessageRequest to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as SubmitVisitorMessageRequest;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is SubmitVisitorMessageRequest&&(identical(other.visitorName, _this.visitorName) || other.visitorName == _this.visitorName)&&(identical(other.company, _this.company) || other.company == _this.company)&&(identical(other.role, _this.role) || other.role == _this.role)&&(identical(other.contact, _this.contact) || other.contact == _this.contact)&&(identical(other.messageType, _this.messageType) || other.messageType == _this.messageType)&&(identical(other.content, _this.content) || other.content == _this.content));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as SubmitVisitorMessageRequest;
  return Object.hash(runtimeType,_this.visitorName,_this.company,_this.role,_this.contact,_this.messageType,_this.content);
}

@override
String toString() {
  final _this = this as SubmitVisitorMessageRequest;
  return 'SubmitVisitorMessageRequest(visitorName: ${_this.visitorName}, company: ${_this.company}, role: ${_this.role}, contact: ${_this.contact}, messageType: ${_this.messageType}, content: ${_this.content})';
}


}

/// @nodoc
abstract mixin class $SubmitVisitorMessageRequestCopyWith<$Res>  {
  factory $SubmitVisitorMessageRequestCopyWith(SubmitVisitorMessageRequest value, $Res Function(SubmitVisitorMessageRequest) _then) = _$SubmitVisitorMessageRequestCopyWithImpl;
@useResult
$Res call({
@JsonKey(name: 'visitor_name') String visitorName, String? company, String? role, String? contact,@JsonKey(name: 'message_type') String messageType, String content
});




}
/// @nodoc
class _$SubmitVisitorMessageRequestCopyWithImpl<$Res>
    implements $SubmitVisitorMessageRequestCopyWith<$Res> {
  _$SubmitVisitorMessageRequestCopyWithImpl(this._self, this._then);

  final SubmitVisitorMessageRequest _self;
  final $Res Function(SubmitVisitorMessageRequest) _then;

/// Create a copy of SubmitVisitorMessageRequest
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? visitorName = null,Object? company = freezed,Object? role = freezed,Object? contact = freezed,Object? messageType = null,Object? content = null,}) {
  return _then(SubmitVisitorMessageRequest(
visitorName: null == visitorName ? _self.visitorName : visitorName // ignore: cast_nullable_to_non_nullable
as String,company: freezed == company ? _self.company : company // ignore: cast_nullable_to_non_nullable
as String?,role: freezed == role ? _self.role : role // ignore: cast_nullable_to_non_nullable
as String?,contact: freezed == contact ? _self.contact : contact // ignore: cast_nullable_to_non_nullable
as String?,messageType: null == messageType ? _self.messageType : messageType // ignore: cast_nullable_to_non_nullable
as String,content: null == content ? _self.content : content // ignore: cast_nullable_to_non_nullable
as String,
  ));
}

}


/// Adds pattern-matching-related methods to [SubmitVisitorMessageRequest].
extension SubmitVisitorMessageRequestPatterns on SubmitVisitorMessageRequest {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _SubmitVisitorMessageRequest value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _SubmitVisitorMessageRequest() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _SubmitVisitorMessageRequest value)  $default,){
final _that = this;
switch (_that) {
case _SubmitVisitorMessageRequest():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _SubmitVisitorMessageRequest value)?  $default,){
final _that = this;
switch (_that) {
case _SubmitVisitorMessageRequest() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function(@JsonKey(name: 'visitor_name')  String visitorName,  String? company,  String? role,  String? contact, @JsonKey(name: 'message_type')  String messageType,  String content)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _SubmitVisitorMessageRequest() when $default != null:
return $default(_that.visitorName,_that.company,_that.role,_that.contact,_that.messageType,_that.content);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function(@JsonKey(name: 'visitor_name')  String visitorName,  String? company,  String? role,  String? contact, @JsonKey(name: 'message_type')  String messageType,  String content)  $default,) {final _that = this;
switch (_that) {
case _SubmitVisitorMessageRequest():
return $default(_that.visitorName,_that.company,_that.role,_that.contact,_that.messageType,_that.content);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function(@JsonKey(name: 'visitor_name')  String visitorName,  String? company,  String? role,  String? contact, @JsonKey(name: 'message_type')  String messageType,  String content)?  $default,) {final _that = this;
switch (_that) {
case _SubmitVisitorMessageRequest() when $default != null:
return $default(_that.visitorName,_that.company,_that.role,_that.contact,_that.messageType,_that.content);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _SubmitVisitorMessageRequest implements SubmitVisitorMessageRequest {
  const _SubmitVisitorMessageRequest({@JsonKey(name: 'visitor_name') required this.visitorName, this.company, this.role, this.contact, @JsonKey(name: 'message_type') this.messageType = 'INTERVIEW_INVITE', required this.content});
  factory _SubmitVisitorMessageRequest.fromJson(Map<String, dynamic> json) => _$SubmitVisitorMessageRequestFromJson(json);

@override@JsonKey(name: 'visitor_name') final  String visitorName;
@override final  String? company;
@override final  String? role;
@override final  String? contact;
@override@JsonKey(name: 'message_type') final  String messageType;
@override final  String content;

/// Create a copy of SubmitVisitorMessageRequest
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$SubmitVisitorMessageRequestCopyWith<_SubmitVisitorMessageRequest> get copyWith => __$SubmitVisitorMessageRequestCopyWithImpl<_SubmitVisitorMessageRequest>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$SubmitVisitorMessageRequestToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _SubmitVisitorMessageRequest&&(identical(other.visitorName, visitorName) || other.visitorName == visitorName)&&(identical(other.company, company) || other.company == company)&&(identical(other.role, role) || other.role == role)&&(identical(other.contact, contact) || other.contact == contact)&&(identical(other.messageType, messageType) || other.messageType == messageType)&&(identical(other.content, content) || other.content == content));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,visitorName,company,role,contact,messageType,content);
}

@override
String toString() {
    return 'SubmitVisitorMessageRequest(visitorName: $visitorName, company: $company, role: $role, contact: $contact, messageType: $messageType, content: $content)';
}


}

/// @nodoc
abstract mixin class _$SubmitVisitorMessageRequestCopyWith<$Res> implements $SubmitVisitorMessageRequestCopyWith<$Res> {
  factory _$SubmitVisitorMessageRequestCopyWith(_SubmitVisitorMessageRequest value, $Res Function(_SubmitVisitorMessageRequest) _then) = __$SubmitVisitorMessageRequestCopyWithImpl;
@override @useResult
$Res call({
@JsonKey(name: 'visitor_name') String visitorName, String? company, String? role, String? contact,@JsonKey(name: 'message_type') String messageType, String content
});




}
/// @nodoc
class __$SubmitVisitorMessageRequestCopyWithImpl<$Res>
    implements _$SubmitVisitorMessageRequestCopyWith<$Res> {
  __$SubmitVisitorMessageRequestCopyWithImpl(this._self, this._then);

  final _SubmitVisitorMessageRequest _self;
  final $Res Function(_SubmitVisitorMessageRequest) _then;

/// Create a copy of SubmitVisitorMessageRequest
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? visitorName = null,Object? company = freezed,Object? role = freezed,Object? contact = freezed,Object? messageType = null,Object? content = null,}) {
  return _then(_SubmitVisitorMessageRequest(
visitorName: null == visitorName ? _self.visitorName : visitorName // ignore: cast_nullable_to_non_nullable
as String,company: freezed == company ? _self.company : company // ignore: cast_nullable_to_non_nullable
as String?,role: freezed == role ? _self.role : role // ignore: cast_nullable_to_non_nullable
as String?,contact: freezed == contact ? _self.contact : contact // ignore: cast_nullable_to_non_nullable
as String?,messageType: null == messageType ? _self.messageType : messageType // ignore: cast_nullable_to_non_nullable
as String,content: null == content ? _self.content : content // ignore: cast_nullable_to_non_nullable
as String,
  ));
}


}


/// @nodoc
mixin _$ProjectLikeStatsDto {

@JsonKey(name: 'project_slug') String get projectSlug;@JsonKey(name: 'like_count') int get likeCount;@JsonKey(name: 'view_count') int get viewCount;
/// Create a copy of ProjectLikeStatsDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$ProjectLikeStatsDtoCopyWith<ProjectLikeStatsDto> get copyWith => _$ProjectLikeStatsDtoCopyWithImpl<ProjectLikeStatsDto>(this as ProjectLikeStatsDto, _$identity);

  /// Serializes this ProjectLikeStatsDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as ProjectLikeStatsDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is ProjectLikeStatsDto&&(identical(other.projectSlug, _this.projectSlug) || other.projectSlug == _this.projectSlug)&&(identical(other.likeCount, _this.likeCount) || other.likeCount == _this.likeCount)&&(identical(other.viewCount, _this.viewCount) || other.viewCount == _this.viewCount));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as ProjectLikeStatsDto;
  return Object.hash(runtimeType,_this.projectSlug,_this.likeCount,_this.viewCount);
}

@override
String toString() {
  final _this = this as ProjectLikeStatsDto;
  return 'ProjectLikeStatsDto(projectSlug: ${_this.projectSlug}, likeCount: ${_this.likeCount}, viewCount: ${_this.viewCount})';
}


}

/// @nodoc
abstract mixin class $ProjectLikeStatsDtoCopyWith<$Res>  {
  factory $ProjectLikeStatsDtoCopyWith(ProjectLikeStatsDto value, $Res Function(ProjectLikeStatsDto) _then) = _$ProjectLikeStatsDtoCopyWithImpl;
@useResult
$Res call({
@JsonKey(name: 'project_slug') String projectSlug,@JsonKey(name: 'like_count') int likeCount,@JsonKey(name: 'view_count') int viewCount
});




}
/// @nodoc
class _$ProjectLikeStatsDtoCopyWithImpl<$Res>
    implements $ProjectLikeStatsDtoCopyWith<$Res> {
  _$ProjectLikeStatsDtoCopyWithImpl(this._self, this._then);

  final ProjectLikeStatsDto _self;
  final $Res Function(ProjectLikeStatsDto) _then;

/// Create a copy of ProjectLikeStatsDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? projectSlug = null,Object? likeCount = null,Object? viewCount = null,}) {
  return _then(ProjectLikeStatsDto(
projectSlug: null == projectSlug ? _self.projectSlug : projectSlug // ignore: cast_nullable_to_non_nullable
as String,likeCount: null == likeCount ? _self.likeCount : likeCount // ignore: cast_nullable_to_non_nullable
as int,viewCount: null == viewCount ? _self.viewCount : viewCount // ignore: cast_nullable_to_non_nullable
as int,
  ));
}

}


/// Adds pattern-matching-related methods to [ProjectLikeStatsDto].
extension ProjectLikeStatsDtoPatterns on ProjectLikeStatsDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _ProjectLikeStatsDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _ProjectLikeStatsDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _ProjectLikeStatsDto value)  $default,){
final _that = this;
switch (_that) {
case _ProjectLikeStatsDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _ProjectLikeStatsDto value)?  $default,){
final _that = this;
switch (_that) {
case _ProjectLikeStatsDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function(@JsonKey(name: 'project_slug')  String projectSlug, @JsonKey(name: 'like_count')  int likeCount, @JsonKey(name: 'view_count')  int viewCount)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _ProjectLikeStatsDto() when $default != null:
return $default(_that.projectSlug,_that.likeCount,_that.viewCount);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function(@JsonKey(name: 'project_slug')  String projectSlug, @JsonKey(name: 'like_count')  int likeCount, @JsonKey(name: 'view_count')  int viewCount)  $default,) {final _that = this;
switch (_that) {
case _ProjectLikeStatsDto():
return $default(_that.projectSlug,_that.likeCount,_that.viewCount);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function(@JsonKey(name: 'project_slug')  String projectSlug, @JsonKey(name: 'like_count')  int likeCount, @JsonKey(name: 'view_count')  int viewCount)?  $default,) {final _that = this;
switch (_that) {
case _ProjectLikeStatsDto() when $default != null:
return $default(_that.projectSlug,_that.likeCount,_that.viewCount);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _ProjectLikeStatsDto implements ProjectLikeStatsDto {
  const _ProjectLikeStatsDto({@JsonKey(name: 'project_slug') required this.projectSlug, @JsonKey(name: 'like_count') this.likeCount = 0, @JsonKey(name: 'view_count') this.viewCount = 0});
  factory _ProjectLikeStatsDto.fromJson(Map<String, dynamic> json) => _$ProjectLikeStatsDtoFromJson(json);

@override@JsonKey(name: 'project_slug') final  String projectSlug;
@override@JsonKey(name: 'like_count') final  int likeCount;
@override@JsonKey(name: 'view_count') final  int viewCount;

/// Create a copy of ProjectLikeStatsDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$ProjectLikeStatsDtoCopyWith<_ProjectLikeStatsDto> get copyWith => __$ProjectLikeStatsDtoCopyWithImpl<_ProjectLikeStatsDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$ProjectLikeStatsDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _ProjectLikeStatsDto&&(identical(other.projectSlug, projectSlug) || other.projectSlug == projectSlug)&&(identical(other.likeCount, likeCount) || other.likeCount == likeCount)&&(identical(other.viewCount, viewCount) || other.viewCount == viewCount));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,projectSlug,likeCount,viewCount);
}

@override
String toString() {
    return 'ProjectLikeStatsDto(projectSlug: $projectSlug, likeCount: $likeCount, viewCount: $viewCount)';
}


}

/// @nodoc
abstract mixin class _$ProjectLikeStatsDtoCopyWith<$Res> implements $ProjectLikeStatsDtoCopyWith<$Res> {
  factory _$ProjectLikeStatsDtoCopyWith(_ProjectLikeStatsDto value, $Res Function(_ProjectLikeStatsDto) _then) = __$ProjectLikeStatsDtoCopyWithImpl;
@override @useResult
$Res call({
@JsonKey(name: 'project_slug') String projectSlug,@JsonKey(name: 'like_count') int likeCount,@JsonKey(name: 'view_count') int viewCount
});




}
/// @nodoc
class __$ProjectLikeStatsDtoCopyWithImpl<$Res>
    implements _$ProjectLikeStatsDtoCopyWith<$Res> {
  __$ProjectLikeStatsDtoCopyWithImpl(this._self, this._then);

  final _ProjectLikeStatsDto _self;
  final $Res Function(_ProjectLikeStatsDto) _then;

/// Create a copy of ProjectLikeStatsDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? projectSlug = null,Object? likeCount = null,Object? viewCount = null,}) {
  return _then(_ProjectLikeStatsDto(
projectSlug: null == projectSlug ? _self.projectSlug : projectSlug // ignore: cast_nullable_to_non_nullable
as String,likeCount: null == likeCount ? _self.likeCount : likeCount // ignore: cast_nullable_to_non_nullable
as int,viewCount: null == viewCount ? _self.viewCount : viewCount // ignore: cast_nullable_to_non_nullable
as int,
  ));
}


}


/// @nodoc
mixin _$TwinChatResponseDto {

 String get answer;@JsonKey(name: 'tools_used') List<String> get toolsUsed; bool get degraded;
/// Create a copy of TwinChatResponseDto
/// with the given fields replaced by the non-null parameter values.
@JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
$TwinChatResponseDtoCopyWith<TwinChatResponseDto> get copyWith => _$TwinChatResponseDtoCopyWithImpl<TwinChatResponseDto>(this as TwinChatResponseDto, _$identity);

  /// Serializes this TwinChatResponseDto to a JSON map.
  Map<String, dynamic> toJson();


@override
bool operator ==(Object other) {
  final _this = this as TwinChatResponseDto;
  return identical(this, other) || (other.runtimeType == runtimeType&&other is TwinChatResponseDto&&(identical(other.answer, _this.answer) || other.answer == _this.answer)&&const DeepCollectionEquality().equals(other.toolsUsed, _this.toolsUsed)&&(identical(other.degraded, _this.degraded) || other.degraded == _this.degraded));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
  final _this = this as TwinChatResponseDto;
  return Object.hash(runtimeType,_this.answer,const DeepCollectionEquality().hash(_this.toolsUsed),_this.degraded);
}

@override
String toString() {
  final _this = this as TwinChatResponseDto;
  return 'TwinChatResponseDto(answer: ${_this.answer}, toolsUsed: ${_this.toolsUsed}, degraded: ${_this.degraded})';
}


}

/// @nodoc
abstract mixin class $TwinChatResponseDtoCopyWith<$Res>  {
  factory $TwinChatResponseDtoCopyWith(TwinChatResponseDto value, $Res Function(TwinChatResponseDto) _then) = _$TwinChatResponseDtoCopyWithImpl;
@useResult
$Res call({
 String answer,@JsonKey(name: 'tools_used') List<String> toolsUsed, bool degraded
});




}
/// @nodoc
class _$TwinChatResponseDtoCopyWithImpl<$Res>
    implements $TwinChatResponseDtoCopyWith<$Res> {
  _$TwinChatResponseDtoCopyWithImpl(this._self, this._then);

  final TwinChatResponseDto _self;
  final $Res Function(TwinChatResponseDto) _then;

/// Create a copy of TwinChatResponseDto
/// with the given fields replaced by the non-null parameter values.
@pragma('vm:prefer-inline') @override $Res call({Object? answer = null,Object? toolsUsed = null,Object? degraded = null,}) {
  return _then(TwinChatResponseDto(
answer: null == answer ? _self.answer : answer // ignore: cast_nullable_to_non_nullable
as String,toolsUsed: null == toolsUsed ? _self.toolsUsed : toolsUsed // ignore: cast_nullable_to_non_nullable
as List<String>,degraded: null == degraded ? _self.degraded : degraded // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}

}


/// Adds pattern-matching-related methods to [TwinChatResponseDto].
extension TwinChatResponseDtoPatterns on TwinChatResponseDto {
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

@optionalTypeArgs TResult maybeMap<TResult extends Object?>(TResult Function( _TwinChatResponseDto value)?  $default,{required TResult orElse(),}){
final _that = this;
switch (_that) {
case _TwinChatResponseDto() when $default != null:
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

@optionalTypeArgs TResult map<TResult extends Object?>(TResult Function( _TwinChatResponseDto value)  $default,){
final _that = this;
switch (_that) {
case _TwinChatResponseDto():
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

@optionalTypeArgs TResult? mapOrNull<TResult extends Object?>(TResult? Function( _TwinChatResponseDto value)?  $default,){
final _that = this;
switch (_that) {
case _TwinChatResponseDto() when $default != null:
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

@optionalTypeArgs TResult maybeWhen<TResult extends Object?>(TResult Function( String answer, @JsonKey(name: 'tools_used')  List<String> toolsUsed,  bool degraded)?  $default,{required TResult orElse(),}) {final _that = this;
switch (_that) {
case _TwinChatResponseDto() when $default != null:
return $default(_that.answer,_that.toolsUsed,_that.degraded);case _:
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

@optionalTypeArgs TResult when<TResult extends Object?>(TResult Function( String answer, @JsonKey(name: 'tools_used')  List<String> toolsUsed,  bool degraded)  $default,) {final _that = this;
switch (_that) {
case _TwinChatResponseDto():
return $default(_that.answer,_that.toolsUsed,_that.degraded);case _:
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

@optionalTypeArgs TResult? whenOrNull<TResult extends Object?>(TResult? Function( String answer, @JsonKey(name: 'tools_used')  List<String> toolsUsed,  bool degraded)?  $default,) {final _that = this;
switch (_that) {
case _TwinChatResponseDto() when $default != null:
return $default(_that.answer,_that.toolsUsed,_that.degraded);case _:
  return null;

}
}

}

/// @nodoc
@JsonSerializable()

class _TwinChatResponseDto implements TwinChatResponseDto {
  const _TwinChatResponseDto({required this.answer, @JsonKey(name: 'tools_used')  List<String> toolsUsed = const <String>[], this.degraded = false}): _toolsUsed = toolsUsed;
  factory _TwinChatResponseDto.fromJson(Map<String, dynamic> json) => _$TwinChatResponseDtoFromJson(json);

@override final  String answer;
 final  List<String> _toolsUsed;
@override@JsonKey(name: 'tools_used') List<String> get toolsUsed {
  if (_toolsUsed is EqualUnmodifiableListView) return _toolsUsed;
  // ignore: implicit_dynamic_type
  return EqualUnmodifiableListView(_toolsUsed);
}

@override@JsonKey() final  bool degraded;

/// Create a copy of TwinChatResponseDto
/// with the given fields replaced by the non-null parameter values.
@override @JsonKey(includeFromJson: false, includeToJson: false)
@pragma('vm:prefer-inline')
_$TwinChatResponseDtoCopyWith<_TwinChatResponseDto> get copyWith => __$TwinChatResponseDtoCopyWithImpl<_TwinChatResponseDto>(this, _$identity);

@override
Map<String, dynamic> toJson() {
  return _$TwinChatResponseDtoToJson(this, );
}

@override
bool operator ==(Object other) {
    return identical(this, other) || (other.runtimeType == runtimeType&&other is _TwinChatResponseDto&&(identical(other.answer, answer) || other.answer == answer)&&const DeepCollectionEquality().equals(other.toolsUsed, _toolsUsed)&&(identical(other.degraded, degraded) || other.degraded == degraded));
}

@JsonKey(includeFromJson: false, includeToJson: false)
@override
int get hashCode {
    return Object.hash(runtimeType,answer,const DeepCollectionEquality().hash(_toolsUsed),degraded);
}

@override
String toString() {
    return 'TwinChatResponseDto(answer: $answer, toolsUsed: $toolsUsed, degraded: $degraded)';
}


}

/// @nodoc
abstract mixin class _$TwinChatResponseDtoCopyWith<$Res> implements $TwinChatResponseDtoCopyWith<$Res> {
  factory _$TwinChatResponseDtoCopyWith(_TwinChatResponseDto value, $Res Function(_TwinChatResponseDto) _then) = __$TwinChatResponseDtoCopyWithImpl;
@override @useResult
$Res call({
 String answer,@JsonKey(name: 'tools_used') List<String> toolsUsed, bool degraded
});




}
/// @nodoc
class __$TwinChatResponseDtoCopyWithImpl<$Res>
    implements _$TwinChatResponseDtoCopyWith<$Res> {
  __$TwinChatResponseDtoCopyWithImpl(this._self, this._then);

  final _TwinChatResponseDto _self;
  final $Res Function(_TwinChatResponseDto) _then;

/// Create a copy of TwinChatResponseDto
/// with the given fields replaced by the non-null parameter values.
@override @pragma('vm:prefer-inline') $Res call({Object? answer = null,Object? toolsUsed = null,Object? degraded = null,}) {
  return _then(_TwinChatResponseDto(
answer: null == answer ? _self.answer : answer // ignore: cast_nullable_to_non_nullable
as String,toolsUsed: null == toolsUsed ? _self._toolsUsed : toolsUsed // ignore: cast_nullable_to_non_nullable
as List<String>,degraded: null == degraded ? _self.degraded : degraded // ignore: cast_nullable_to_non_nullable
as bool,
  ));
}


}

// dart format on
