// modules/lock.bicep  (deployed to whichever group main.bicep scopes it to)
param lockName string

resource lock 'Microsoft.Authorization/locks@2020-05-01' = {
  name: lockName
  properties: {
    level: 'CanNotDelete'
    notes: 'Remove before deleting anything in this group; the next deploy puts it back.'
  }
}
