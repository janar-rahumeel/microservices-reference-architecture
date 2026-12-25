token_value = ARGV.fetch(0)

unless PersonalAccessToken.find_by_token(token_value)
  token = User.admins.order(:id).first.personal_access_tokens.build(
    name: 'mra-demo',
    scopes: ['api'],
    expires_at: 365.days.from_now
  )
  token.set_token(token_value)
  token.save!
end
